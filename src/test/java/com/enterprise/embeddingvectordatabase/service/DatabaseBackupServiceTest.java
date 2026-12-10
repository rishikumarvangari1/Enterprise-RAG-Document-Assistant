package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.backup.DatabaseBackupResult;
import com.enterprise.embeddingvectordatabase.config.DatabaseBackupProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseBackupServiceTest {

    private static final String DATABASE_URL =
            "jdbc:postgresql://example.neon.tech:5432/neondb"
                    + "?sslmode=require&channel_binding=require";

    private static final String TEST_USERNAME = "test-user";
    private static final String TEST_PASSWORD = "test-password";

    @TempDir
    Path tempDirectory;

    @Test
    void shouldRejectBackupWhenDisabled() {

        DatabaseBackupProperties properties = properties(false);
        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();

        DatabaseBackupService service = service(properties, runner);

        assertThrows(
                IllegalStateException.class,
                service::createBackup
        );

        assertTrue(runner.commands.isEmpty());
        assertFalse(Files.exists(tempDirectory.resolve("backups")));
    }

    @Test
    void shouldCreateBackupSuccessfully() throws IOException {

        DatabaseBackupProperties properties = properties(true);
        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();

        DatabaseBackupService service = service(properties, runner);

        DatabaseBackupResult result = service.createBackup();

        assertTrue(result.success());
        assertNotNull(result.fileName());
        assertTrue(result.fileName().startsWith("enterprise-rag-"));
        assertTrue(result.fileName().endsWith(".dump"));

        Path backupFile = tempDirectory
                .resolve("backups")
                .resolve(result.fileName());

        assertTrue(Files.isRegularFile(backupFile));
        assertTrue(Files.size(backupFile) > 0);
        assertEquals(1, runner.commands.size());

        List<String> command = runner.commands.get(0);

        assertTrue(command.contains("--format=custom"));
        assertTrue(command.contains("--no-owner"));
        assertTrue(command.contains("--no-acl"));
        assertTrue(command.contains("--host=example.neon.tech"));
        assertTrue(command.contains("--port=5432"));
        assertTrue(command.contains("--username=" + TEST_USERNAME));
        assertTrue(command.contains("--dbname=neondb"));

        assertEquals(TEST_PASSWORD, runner.lastPassword);
        assertEquals(DATABASE_URL, runner.lastDatabaseUrl);
    }

    @Test
    void shouldDeletePartialBackupWhenCommandFails() {

        DatabaseBackupProperties properties = properties(true);

        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();
        runner.createBackupFile = false;
        runner.createEmptyBackupFile = true;
        runner.writePartialFileBeforeFailure = true;
        runner.failExecution = true;

        DatabaseBackupService service = service(properties, runner);

        assertThrows(
                IllegalStateException.class,
                service::createBackup
        );

        Path backupDirectory = tempDirectory.resolve("backups");

        try (var files = Files.list(backupDirectory)) {
            assertEquals(0, files.count());
        } catch (IOException exception) {
            fail("Unable to inspect backup directory.", exception);
        }
    }

    @Test
    void shouldRejectEmptyBackupFile() {

        DatabaseBackupProperties properties = properties(true);

        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();
        runner.createBackupFile = false;
        runner.createEmptyBackupFile = true;

        DatabaseBackupService service = service(properties, runner);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                service::createBackup
        );

        assertTrue(exception.getMessage().contains(
                "without producing a valid backup file"
        ));

        Path backupDirectory = tempDirectory.resolve("backups");

        try (var files = Files.list(backupDirectory)) {
            assertEquals(0, files.count());
        } catch (IOException ioException) {
            fail("Unable to inspect backup directory.", ioException);
        }
    }

    @Test
    void shouldListBackupsNewestFirst() throws IOException {

        DatabaseBackupProperties properties = properties(false);
        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();

        DatabaseBackupService service = service(properties, runner);

        Path backupDirectory = tempDirectory.resolve("backups");
        Files.createDirectories(backupDirectory);

        Path olderBackup = Files.writeString(
                backupDirectory.resolve("older.dump"),
                "older backup"
        );

        Path newerBackup = Files.writeString(
                backupDirectory.resolve("newer.dump"),
                "newer backup"
        );

        Files.writeString(
                backupDirectory.resolve("ignored.txt"),
                "not a backup"
        );

        Files.setLastModifiedTime(
                olderBackup,
                FileTime.from(Instant.parse("2026-01-01T10:00:00Z"))
        );

        Files.setLastModifiedTime(
                newerBackup,
                FileTime.from(Instant.parse("2026-01-02T10:00:00Z"))
        );

        var backups = service.listBackups();

        assertEquals(2, backups.size());
        assertEquals("newer.dump", backups.get(0).fileName());
        assertEquals("older.dump", backups.get(1).fileName());
        assertTrue(backups.get(0).sizeBytes() > 0);
    }

    @Test
    void shouldReturnEmptyListWhenBackupDirectoryDoesNotExist() {

        DatabaseBackupService service = service(
                properties(false),
                new FakePostgresCommandRunner()
        );

        assertTrue(service.listBackups().isEmpty());
    }

    @Test
    void shouldValidateExistingBackup() throws IOException {

        DatabaseBackupProperties properties = properties(false);
        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();

        DatabaseBackupService service = service(properties, runner);

        Path backupDirectory = tempDirectory.resolve("backups");
        Files.createDirectories(backupDirectory);

        String fileName = "valid-backup.dump";

        Files.writeString(
                backupDirectory.resolve(fileName),
                "fake backup content"
        );

        DatabaseBackupResult result = service.validateBackup(fileName);

        assertTrue(result.success());
        assertEquals(fileName, result.fileName());
        assertTrue(result.message().contains("readable"));

        assertEquals(1, runner.commands.size());
        assertEquals("pg_restore", runner.commands.get(0).get(0));
        assertEquals("--list", runner.commands.get(0).get(1));
    }

    @Test
    void shouldRejectInvalidBackupFilename() {

        DatabaseBackupService service = service(
                properties(false),
                new FakePostgresCommandRunner()
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.validateBackup("../outside.dump")
        );
    }

    @Test
    void shouldRejectMissingBackupFile() {

        DatabaseBackupService service = service(
                properties(false),
                new FakePostgresCommandRunner()
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.validateBackup("missing.dump")
        );
    }

    @Test
    void shouldRejectRestoreWhenDisabled() throws IOException {

        DatabaseBackupProperties properties = properties(false);
        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();

        DatabaseBackupService service = service(properties, runner);

        assertThrows(
                IllegalStateException.class,
                () -> service.restoreBackup(
                        "valid-backup.dump",
                        "RESTORE example.neon.tech:5432/neondb"
                )
        );

        assertTrue(runner.commands.isEmpty());
    }

    @Test
    void shouldRejectRestoreWithIncorrectConfirmation() throws IOException {

        DatabaseBackupProperties properties = properties(false);
        properties.setRestoreEnabled(true);

        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();

        Path backupDirectory = tempDirectory.resolve("backups");
        Files.createDirectories(backupDirectory);

        Files.writeString(
                backupDirectory.resolve("valid-backup.dump"),
                "fake backup content"
        );

        DatabaseBackupService service = service(properties, runner);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.restoreBackup(
                        "valid-backup.dump",
                        "RESTORE wrong-database"
                )
        );

        assertTrue(runner.commands.isEmpty());
    }

    @Test
    void shouldNotRestoreWhenArchiveValidationFails() throws IOException {

        DatabaseBackupProperties properties = properties(false);
        properties.setRestoreEnabled(true);

        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();
        runner.failExecution = true;

        Path backupDirectory = tempDirectory.resolve("backups");
        Files.createDirectories(backupDirectory);

        Files.writeString(
                backupDirectory.resolve("valid-backup.dump"),
                "fake backup content"
        );

        DatabaseBackupService service = service(properties, runner);

        assertThrows(
                IllegalStateException.class,
                () -> service.restoreBackup(
                        "valid-backup.dump",
                        "RESTORE example.neon.tech:5432/neondb"
                )
        );

        assertEquals(1, runner.commands.size());
        assertEquals("pg_restore", runner.commands.get(0).get(0));
        assertEquals("--list", runner.commands.get(0).get(1));
    }

    @Test
    void shouldRestoreValidatedBackupSuccessfully() throws IOException {

        DatabaseBackupProperties properties = properties(false);
        properties.setRestoreEnabled(true);

        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();

        Path backupDirectory = tempDirectory.resolve("backups");
        Files.createDirectories(backupDirectory);

        String fileName = "valid-backup.dump";

        Files.writeString(
                backupDirectory.resolve(fileName),
                "fake backup content"
        );

        DatabaseBackupService service = service(properties, runner);

        DatabaseBackupResult result = service.restoreBackup(
                fileName,
                "RESTORE example.neon.tech:5432/neondb"
        );

        assertTrue(result.success());
        assertEquals(fileName, result.fileName());
        assertTrue(result.message().contains("successfully"));

        // First command validates the archive.
        // Second command performs the simulated restore.
        assertEquals(2, runner.commands.size());

        List<String> validationCommand = runner.commands.get(0);
        List<String> restoreCommand = runner.commands.get(1);

        assertEquals("pg_restore", validationCommand.get(0));
        assertEquals("--list", validationCommand.get(1));

        assertEquals("pg_restore", restoreCommand.get(0));
        assertTrue(restoreCommand.contains("--clean"));
        assertTrue(restoreCommand.contains("--if-exists"));
        assertTrue(restoreCommand.contains("--no-owner"));
        assertTrue(restoreCommand.contains("--no-acl"));
        assertTrue(restoreCommand.contains("--exit-on-error"));
        assertTrue(restoreCommand.contains("--single-transaction"));
        assertTrue(restoreCommand.contains("--host=example.neon.tech"));
        assertTrue(restoreCommand.contains("--port=5432"));
        assertTrue(restoreCommand.contains("--username=" + TEST_USERNAME));
        assertTrue(restoreCommand.contains("--dbname=neondb"));
        assertTrue(restoreCommand.contains(
                backupDirectory.resolve(fileName).toString()
        ));

        assertEquals(TEST_PASSWORD, runner.lastPassword);
        assertEquals(DATABASE_URL, runner.lastDatabaseUrl);
    }

    @Test
    void shouldRejectSymbolicLinkBackupDirectoryDuringCreation() throws IOException {

        Path actualDirectory = tempDirectory.resolve("actual-backups");
        Path linkedDirectory = tempDirectory.resolve("backups-link");

        Files.createDirectories(actualDirectory);
        createSymbolicLinkOrAbort(linkedDirectory, actualDirectory);

        DatabaseBackupProperties properties = properties(true);
        properties.setDirectory(linkedDirectory.toString());

        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();
        DatabaseBackupService service = service(properties, runner);

        assertThrows(
                IllegalStateException.class,
                service::createBackup
        );

        assertTrue(runner.commands.isEmpty());

        try (var files = Files.list(actualDirectory)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void shouldRejectSymbolicLinkBackupDirectoryDuringListing() throws IOException {

        Path actualDirectory = tempDirectory.resolve("actual-backups");
        Path linkedDirectory = tempDirectory.resolve("backups-link");

        Files.createDirectories(actualDirectory);
        createSymbolicLinkOrAbort(linkedDirectory, actualDirectory);

        DatabaseBackupProperties properties = properties(false);
        properties.setDirectory(linkedDirectory.toString());

        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();
        DatabaseBackupService service = service(properties, runner);

        assertThrows(
                IllegalStateException.class,
                service::listBackups
        );

        assertTrue(runner.commands.isEmpty());
    }

    @Test
    void shouldRejectSymbolicLinkBackupFileDuringValidation() throws IOException {

        Path backupDirectory = tempDirectory.resolve("backups");
        Path outsideBackup = tempDirectory.resolve("outside.dump");
        Path linkedBackup = backupDirectory.resolve("linked.dump");

        Files.createDirectories(backupDirectory);
        Files.writeString(outsideBackup, "outside backup content");

        createSymbolicLinkOrAbort(linkedBackup, outsideBackup);

        DatabaseBackupProperties properties = properties(false);
        FakePostgresCommandRunner runner = new FakePostgresCommandRunner();

        DatabaseBackupService service = service(properties, runner);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.validateBackup("linked.dump")
        );

        assertTrue(runner.commands.isEmpty());
    }

    @Test
    void shouldIgnoreSymbolicLinkBackupFilesWhenListing() throws IOException {

        Path backupDirectory = tempDirectory.resolve("backups");
        Path outsideBackup = tempDirectory.resolve("outside.dump");

        Files.createDirectories(backupDirectory);

        Files.writeString(
                backupDirectory.resolve("valid.dump"),
                "valid backup content"
        );

        Files.writeString(
                outsideBackup,
                "outside backup content"
        );

        createSymbolicLinkOrAbort(
                backupDirectory.resolve("linked.dump"),
                outsideBackup
        );

        DatabaseBackupService service = service(
                properties(false),
                new FakePostgresCommandRunner()
        );

        var backups = service.listBackups();

        assertEquals(1, backups.size());
        assertEquals("valid.dump", backups.get(0).fileName());
    }

    private void createSymbolicLinkOrAbort(
            Path link,
            Path target) throws IOException {

        try {
            Files.createSymbolicLink(link, target);
        } catch (IOException | UnsupportedOperationException | SecurityException exception) {
            Assumptions.abort(
                    "Symbolic links are unavailable on this system: "
                            + exception.getMessage()
            );
        }
    }
    private DatabaseBackupProperties properties(boolean enabled) {

        DatabaseBackupProperties properties =
                new DatabaseBackupProperties();

        properties.setEnabled(enabled);
        properties.setDirectory(
                tempDirectory.resolve("backups").toString()
        );
        properties.setPgDumpPath("pg_dump");
        properties.setPgRestorePath("pg_restore");

        return properties;
    }

    private DatabaseBackupService service(
            DatabaseBackupProperties properties,
            PostgresCommandRunner runner) {

        return new DatabaseBackupService(
                properties,
                runner,
                DATABASE_URL,
                TEST_USERNAME,
                TEST_PASSWORD
        );
    }

    private static class FakePostgresCommandRunner
            implements PostgresCommandRunner {

        private final List<List<String>> commands = new ArrayList<>();

        private String lastPassword;
        private String lastDatabaseUrl;

        private boolean createBackupFile = true;
        private boolean createEmptyBackupFile;
        private boolean failExecution;
        private boolean writePartialFileBeforeFailure;

        @Override
        public void execute(
                List<String> command,
                String databasePassword,
                String directDatabaseUrl) {

            commands.add(List.copyOf(command));
            lastPassword = databasePassword;
            lastDatabaseUrl = directDatabaseUrl;

            try {
                for (String argument : command) {

                    if (argument.startsWith("--file=")) {

                        Path backupFile = Path.of(
                                argument.substring("--file=".length())
                        );

                        if (createBackupFile || writePartialFileBeforeFailure) {
                            Files.writeString(
                                    backupFile,
                                    createBackupFile
                                            ? "fake backup content"
                                            : "partial backup"
                            );
                        } else if (createEmptyBackupFile) {
                            Files.createFile(backupFile);
                        }

                        break;
                    }
                }
            } catch (IOException exception) {
                throw new IllegalStateException(
                        "Fake backup file creation failed.",
                        exception
                );
            }

            if (failExecution) {
                throw new IllegalStateException(
                        "Simulated PostgreSQL command failure."
                );
            }
        }
    }
}