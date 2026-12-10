package com.enterprise.embeddingvectordatabase.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.database-backup")
public class DatabaseBackupProperties {

    private boolean enabled = false;
    private String directory = "./database-backups";
    private String pgDumpPath = "pg_dump";
    private String pgRestorePath = "pg_restore";
    private boolean restoreEnabled = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getDirectory() {
        return directory;
    }

    public void setDirectory(String directory) {
        this.directory = directory;
    }

    public String getPgDumpPath() {
        return pgDumpPath;
    }

    public void setPgDumpPath(String pgDumpPath) {
        this.pgDumpPath = pgDumpPath;
    }

    public String getPgRestorePath() {
        return pgRestorePath;
    }

    public void setPgRestorePath(String pgRestorePath) {
        this.pgRestorePath = pgRestorePath;
    }

    public boolean isRestoreEnabled() {
        return restoreEnabled;
    }

    public void setRestoreEnabled(boolean restoreEnabled) {
        this.restoreEnabled = restoreEnabled;
    }
}