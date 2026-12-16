package com.enterprise.embeddingvectordatabase.service;

import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
public class SystemPostgresCommandRunner implements PostgresCommandRunner {

    private static final Duration PROCESS_TIMEOUT = Duration.ofMinutes(10);

    @Override
    public void execute(
            List<String> command,
            String databasePassword,
            String directDatabaseUrl) {

        Path outputFile = null;
        Process process = null;

        try {
            outputFile = Files.createTempFile(
                    "enterprise-rag-postgres-",
                    ".log"
            );

            ProcessBuilder processBuilder = new ProcessBuilder(command);
            processBuilder.redirectErrorStream(true);
            processBuilder.redirectOutput(outputFile.toFile());

            Map<String, String> environment = processBuilder.environment();

            // Never pass the database password as a command-line argument.
            if (databasePassword != null) {
                environment.put("PGPASSWORD", databasePassword);
            }

            String sslMode = queryParameter(directDatabaseUrl, "sslmode");
            if (sslMode != null) {
                environment.put("PGSSLMODE", sslMode);
            }

            String channelBinding =
                    queryParameter(directDatabaseUrl, "channel_binding");

            if (channelBinding != null) {
                environment.put("PGCHANNELBINDING", channelBinding);
            }

            process = processBuilder.start();

            boolean completed = process.waitFor(
                    PROCESS_TIMEOUT.toMillis(),
                    TimeUnit.MILLISECONDS
            );

            if (!completed) {
                process.destroyForcibly();
                process.waitFor();

                throw new IllegalStateException(
                        "PostgreSQL utility timed out after 10 minutes."
                );
            }

            if (process.exitValue() != 0) {
                throw new IllegalStateException(
                        "PostgreSQL utility failed with exit code "
                                + process.exitValue()
                                + ". Diagnostic output was withheld."
                );
            }

        } catch (InterruptedException exception) {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "PostgreSQL utility execution was interrupted.",
                    exception
            );

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to execute PostgreSQL utility.",
                    exception
            );

        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();

                try {
                    process.waitFor();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }

            if (outputFile != null) {
                try {
                    Files.deleteIfExists(outputFile);
                } catch (IOException ignored) {
                    // Do not hide the original process result.
                }
            }
        }
    }


    private String queryParameter(String databaseUrl, String parameter) {

        String url = databaseUrl;

        if (url.startsWith("jdbc:")) {
            url = url.substring("jdbc:".length());
        }

        URI uri = URI.create(url);
        String query = uri.getRawQuery();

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