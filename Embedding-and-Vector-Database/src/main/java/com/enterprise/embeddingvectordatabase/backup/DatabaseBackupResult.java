package com.enterprise.embeddingvectordatabase.backup;

public record DatabaseBackupResult(
        boolean success,
        String fileName,
        String message
) {
}