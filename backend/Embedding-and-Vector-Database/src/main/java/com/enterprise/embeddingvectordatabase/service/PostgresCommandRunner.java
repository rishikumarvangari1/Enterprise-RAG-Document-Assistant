package com.enterprise.embeddingvectordatabase.service;

import java.util.List;

public interface PostgresCommandRunner {

    void execute(
            List<String> command,
            String databasePassword,
            String directDatabaseUrl
    );
}