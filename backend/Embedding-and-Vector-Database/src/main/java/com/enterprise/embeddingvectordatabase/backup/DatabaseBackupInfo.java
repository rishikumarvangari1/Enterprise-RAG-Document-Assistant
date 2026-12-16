package com.enterprise.embeddingvectordatabase.backup;

import java.time.Instant;

public record DatabaseBackupInfo(
        String fileName,
        long sizeBytes,
        Instant createdAt
) {
}