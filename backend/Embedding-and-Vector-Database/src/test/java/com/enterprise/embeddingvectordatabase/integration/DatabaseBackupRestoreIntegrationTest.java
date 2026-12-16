package com.enterprise.embeddingvectordatabase.integration;

import com.enterprise.embeddingvectordatabase.backup.DatabaseBackupResult;
import com.enterprise.embeddingvectordatabase.config.DatabaseBackupProperties;
import com.enterprise.embeddingvectordatabase.service.DatabaseBackupService;
import com.enterprise.embeddingvectordatabase.service.SystemPostgresCommandRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class DatabaseBackupRestoreIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("backup_restore_test")
                    .withUsername("backup_test_user")
                    .withPassword("backup_test_password");

    @TempDir
    Path temporaryDirectory;

    @Test
    void shouldCreateRealBackupAndRestoreOriginalDatabaseData() throws Exception {

        String jdbcUrl = postgres.getJdbcUrl();

        try (Connection connection = DriverManager.getConnection(
                jdbcUrl,
                postgres.getUsername(),
                postgres.getPassword());
             Statement statement = connection.createStatement()) {

            statement.execute("""
                    CREATE TABLE backup_restore_probe (
                        id INTEGER PRIMARY KEY,
                        value TEXT NOT NULL
                    )
                    """);
        }

        try (Connection connection = DriverManager.getConnection(
                jdbcUrl,
                postgres.getUsername(),
                postgres.getPassword());
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO backup_restore_probe (id, value) VALUES (?, ?)")) {

            insert.setInt(1, 1);
            insert.setString(2, "original-backup-value");
            insert.executeUpdate();
        }

        DatabaseBackupProperties properties = new DatabaseBackupProperties();
        properties.setEnabled(true);
        properties.setRestoreEnabled(false);
        properties.setDirectory(temporaryDirectory.toString());
        properties.setPgDumpPath(
                System.getProperty("pg.dump.path", "pg_dump")
        );
        properties.setPgRestorePath(
                System.getProperty("pg.restore.path", "pg_restore")
        );

        DatabaseBackupService service = new DatabaseBackupService(
                properties,
                new SystemPostgresCommandRunner(),
                jdbcUrl,
                postgres.getUsername(),
                postgres.getPassword()
        );

        DatabaseBackupResult backup = service.createBackup();

        assertTrue(backup.success());
        assertNotNull(backup.fileName());

        Path backupFile = temporaryDirectory.resolve(backup.fileName());

        assertTrue(Files.isRegularFile(backupFile));
        assertTrue(Files.size(backupFile) > 0);

        DatabaseBackupResult validation =
                service.validateBackup(backup.fileName());

        assertTrue(validation.success());

        try (Connection connection = DriverManager.getConnection(
                jdbcUrl,
                postgres.getUsername(),
                postgres.getPassword());
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("""
                    UPDATE backup_restore_probe
                    SET value = 'modified-after-backup'
                    WHERE id = 1
                    """);

            statement.executeUpdate("""
                    INSERT INTO backup_restore_probe (id, value)
                    VALUES (2, 'new-after-backup')
                    """);
        }

        properties.setRestoreEnabled(true);

        URI databaseUri = URI.create(
                jdbcUrl.substring("jdbc:".length())
        );

        int port = databaseUri.getPort() > 0
                ? databaseUri.getPort()
                : 5432;

        String databaseName = databaseUri.getPath().substring(1);

        String confirmation = "RESTORE "
                + databaseUri.getHost()
                + ":"
                + port
                + "/"
                + databaseName;

        DatabaseBackupResult restore = service.restoreBackup(
                backup.fileName(),
                confirmation
        );

        assertTrue(restore.success());

        try (Connection connection = DriverManager.getConnection(
                jdbcUrl,
                postgres.getUsername(),
                postgres.getPassword());
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT id, value
                     FROM backup_restore_probe
                     ORDER BY id
                     """)) {

            assertTrue(result.next());
            assertEquals(1, result.getInt("id"));
            assertEquals("original-backup-value", result.getString("value"));

            assertFalse(
                    result.next(),
                    "The row inserted after the backup should not exist after restoration."
            );
        }
    }
}