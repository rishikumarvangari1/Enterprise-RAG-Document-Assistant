package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemPostgresCommandRunnerTest {

    private final SystemPostgresCommandRunner runner =
            new SystemPostgresCommandRunner();

    private static final String TEST_DATABASE_URL =
            "jdbc:postgresql://localhost:5432/testdb"
                    + "?sslmode=require&channel_binding=require";

    @Test
    void shouldExecuteSuccessfulCommand() {

        List<String> command = List.of(
                "cmd.exe",
                "/c",
                "exit",
                "0"
        );

        assertDoesNotThrow(() ->
                runner.execute(command, "test-password", TEST_DATABASE_URL)
        );
    }

    @Test
    void shouldReportNonZeroExitCode() {

        List<String> command = List.of(
                "cmd.exe",
                "/c",
                "echo",
                "simulated-command-failure",
                "1>&2",
                "&",
                "exit",
                "7"
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> runner.execute(
                        command,
                        "test-password",
                        TEST_DATABASE_URL
                )
        );

        assertTrue(exception.getMessage().contains("exit code 7"));
        assertTrue(exception.getMessage().contains(
                "Diagnostic output was withheld."
        ));
        org.junit.jupiter.api.Assertions.assertFalse(
                exception.getMessage().contains("simulated-command-failure")
        );
    }

    @Test
    void shouldReportInvalidExecutable() {

        List<String> command = List.of(
                "nonexistent-postgres-test-executable-12345.exe"
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> runner.execute(
                        command,
                        "test-password",
                        TEST_DATABASE_URL
                )
        );

        assertTrue(exception.getMessage().contains(
                "Unable to execute PostgreSQL utility."
        ));
    }
}