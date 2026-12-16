package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.backup.DatabaseBackupInfo;
import com.enterprise.embeddingvectordatabase.backup.DatabaseBackupResult;
import com.enterprise.embeddingvectordatabase.config.DatabaseBackupProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Service
public class DatabaseBackupService {

    private static final DateTimeFormatter FILE_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
                    .withZone(ZoneOffset.UTC);

    private final DatabaseBackupProperties properties;
    private final PostgresCommandRunner commandRunner;
    private final String directDatabaseUrl;
    private final String databaseUsername;
    private final String databasePassword;

    public DatabaseBackupService(
            DatabaseBackupProperties properties,
            PostgresCommandRunner commandRunner,
            @Value("${app.database.direct-url}") String directDatabaseUrl,
            @Value("${spring.datasource.username}") String databaseUsername,
            @Value("${spring.datasource.password}") String databasePassword) {

        this.properties = properties;
        this.commandRunner = commandRunner;
        this.directDatabaseUrl = directDatabaseUrl;
        this.databaseUsername = databaseUsername;
        this.databasePassword = databasePassword;
    }

    public DatabaseBackupResult createBackup() {

        if (!properties.isEnabled()) {
            throw new IllegalStateException(
                    "Database backup is disabled. Enable DATABASE_BACKUP_ENABLED explicitly."
            );
        }

        Path backupDirectory = getBackupDirectory();
        Path backupFile = null;

        try {
            if (Files.isSymbolicLink(backupDirectory)) {
                throw new IllegalStateException(
                        "The backup directory must not be a symbolic link."
                );
            }

            Files.createDirectories(backupDirectory);
            backupDirectory = backupDirectory.toRealPath();

            String fileName = "enterprise-rag-"
                    + FILE_TIMESTAMP.format(Instant.now())
                    + "-"
                    + UUID.randomUUID()
                    + ".dump";

            backupFile = backupDirectory.resolve(fileName).normalize();

            if (!backupFile.getParent().equals(backupDirectory)) {
                throw new IllegalStateException(
                        "Invalid backup destination."
                );
            }

            List<String> command = List.of(
                    properties.getPgDumpPath(),
                    "--format=custom",
                    "--no-owner",
                    "--no-acl",
                    "--no-password",
                    "--file=" + backupFile,
                    "--host=" + databaseHost(),
                    "--port=" + databasePort(),
                    "--username=" + databaseUsername,
                    "--dbname=" + databaseName()
            );

            commandRunner.execute(
                    command,
                    databasePassword,
                    directDatabaseUrl
            );

            if (!Files.isRegularFile(backupFile)
                    || Files.size(backupFile) == 0) {
                throw new IllegalStateException(
                        "pg_dump completed without producing a valid backup file."
                );
            }

            return new DatabaseBackupResult(
                    true,
                    fileName,
                    "Database backup created successfully."
            );

        } catch (Exception exception) {

            if (backupFile != null) {
                try {
                    Files.deleteIfExists(backupFile);
                } catch (IOException ignored) {
                    // Preserve the original backup failure.
                }
            }

            if (exception instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }

            throw new IllegalStateException(
                    "Database backup failed. Check internal diagnostics for details.",
                    exception
            );
        }
    }

    public List<DatabaseBackupInfo> listBackups() {

        Path backupDirectory = getBackupDirectory();

        if (Files.isSymbolicLink(backupDirectory)) {
            throw new IllegalStateException(
                    "The backup directory must not be a symbolic link."
            );
        }

        if (!Files.isDirectory(backupDirectory)) {
            return List.of();
        }

        try {
            backupDirectory = backupDirectory.toRealPath();

            try (Stream<Path> files = Files.list(backupDirectory)) {
                return files
                        .filter(path -> Files.isRegularFile(
                                path,
                                LinkOption.NOFOLLOW_LINKS
                        ))
                        .filter(path -> path.getFileName()
                                .toString()
                                .endsWith(".dump"))
                        .map(this::toBackupInfo)
                        .sorted(Comparator.comparing(
                                DatabaseBackupInfo::createdAt
                        ).reversed())
                        .toList();
            }

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to list database backups.",
                    exception
            );
        }
    }

    public DatabaseBackupResult validateBackup(String fileName) {

        Path backupFile = resolveBackupFile(fileName);

        if (!Files.isRegularFile(backupFile)) {
            throw new IllegalArgumentException(
                    "The requested backup file does not exist."
            );
        }

        try {
            List<String> command = List.of(
                    properties.getPgRestorePath(),
                    "--list",
                    backupFile.toString()
            );

            commandRunner.execute(
                    command,
                    databasePassword,
                    directDatabaseUrl
            );

            return new DatabaseBackupResult(
                    true,
                    fileName,
                    "Backup archive is readable by pg_restore."
            );

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Backup validation failed. Check internal diagnostics for details.",
                    exception
            );
        }
    }

    /**
     * Restores a validated backup into the configured database.
     *
     * This operation is destructive and requires:
     * 1. Explicit restore enablement.
     * 2. Exact confirmation of the target database name.
     *
     * No REST endpoint should expose this operation without
     * authentication and additional authorization controls.
     */
    public DatabaseBackupResult restoreBackup(
            String fileName,
            String confirmation) {

        if (!properties.isRestoreEnabled()) {
            throw new IllegalStateException(
                    "Database restore is disabled. Enable DATABASE_RESTORE_ENABLED explicitly."
            );
        }

        Path backupFile = resolveBackupFile(fileName);

        try {
            if (!Files.isRegularFile(backupFile)
                    || Files.size(backupFile) == 0) {
                throw new IllegalArgumentException(
                        "The requested backup file does not exist or is empty."
                );
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to inspect the requested backup file.",
                    exception
            );
        }

        String expectedConfirmation = "RESTORE " + databaseHost() + ":" + databasePort() + "/" + databaseName();

        if (!expectedConfirmation.equals(confirmation)) {
            throw new IllegalArgumentException(
                    "Restore confirmation does not match the target database."
            );
        }

        // Validate the archive before executing any destructive command.
        validateBackup(fileName);

        List<String> command = List.of(
                properties.getPgRestorePath(),
                "--clean",
                "--if-exists",
                "--no-owner",
                "--no-acl",
                "--no-password",
                "--exit-on-error",
                "--single-transaction",
                "--host=" + databaseHost(),
                "--port=" + databasePort(),
                "--username=" + databaseUsername,
                "--dbname=" + databaseName(),
                backupFile.toString()
        );

        try {
            commandRunner.execute(
                    command,
                    databasePassword,
                    directDatabaseUrl
            );

            return new DatabaseBackupResult(
                    true,
                    fileName,
                    "Database restore completed successfully."
            );

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Database restore failed. The transaction should have been rolled back if PostgreSQL rejected the restore.",
                    exception
            );
        }
    }
    private Path getBackupDirectory() {
        return Path.of(properties.getDirectory())
                .toAbsolutePath()
                .normalize();
    }

    private Path resolveBackupFile(String fileName) {

        if (fileName == null
                || !fileName.matches("[A-Za-z0-9._-]+\\.dump")) {
            throw new IllegalArgumentException(
                    "Invalid backup filename."
            );
        }

        Path directory = getBackupDirectory();

        try {
            if (Files.isSymbolicLink(directory)) {
                throw new IllegalArgumentException(
                        "The backup directory must not be a symbolic link."
                );
            }

            if (Files.isDirectory(directory)) {
                directory = directory.toRealPath();
            }

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to resolve the backup directory.",
                    exception
            );
        }

        Path file = directory.resolve(fileName).normalize();

        if (!file.getParent().equals(directory)) {
            throw new IllegalArgumentException(
                    "Backup file must be inside the configured backup directory."
            );
        }

        if (Files.isSymbolicLink(file)) {
            throw new IllegalArgumentException(
                    "Symbolic links are not valid backup files."
            );
        }

        return file;
    }

    private DatabaseBackupInfo toBackupInfo(Path file) {
        try {
            return new DatabaseBackupInfo(
                    file.getFileName().toString(),
                    Files.size(file),
                    Files.getLastModifiedTime(file).toInstant()
            );
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to read backup file information.",
                    exception
            );
        }
    }

    private URI databaseUri() {

        String url = directDatabaseUrl;

        if (url.startsWith("jdbc:")) {
            url = url.substring("jdbc:".length());
        }

        URI uri = URI.create(url);

        if (!"postgresql".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || uri.getPath() == null
                || uri.getPath().length() < 2) {
            throw new IllegalStateException(
                    "The direct database URL is not a valid PostgreSQL URL."
            );
        }

        return uri;
    }

    private String databaseHost() {
        return databaseUri().getHost();
    }

    private String databasePort() {
        int port = databaseUri().getPort();
        return Integer.toString(port > 0 ? port : 5432);
    }

    private String databaseName() {
        return databaseUri().getPath().substring(1);
    }

    private String databaseQueryParameter(String parameter) {

        String query = databaseUri().getRawQuery();

        if (query == null) {
            return null;
        }

        for (String pair : query.split("&")) {
            String[] parts = pair.split("=", 2);

            if (parts.length == 2
                    && URLDecoder.decode(
                            parts[0],
                            StandardCharsets.UTF_8
                    ).equals(parameter)) {

                return URLDecoder.decode(
                        parts[1],
                        StandardCharsets.UTF_8
                );
            }
        }

        return null;
    }
}