package com.enterprise.embeddingvectordatabase.config;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.ollama.OllamaEmbeddingModel;

import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalOllamaEmbeddingConfigTest {

    private final LocalOllamaEmbeddingConfig config =
            new LocalOllamaEmbeddingConfig();

    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldRejectZeroConnectTimeout() {
        assertThrows(
                IllegalArgumentException.class,
                () -> config.ollamaEmbeddingModel(
                        "http://localhost:11434",
                        "nomic-embed-text:latest",
                        768, 0, 60, ""
                )
        );
    }

    @Test
    void shouldRejectNegativeConnectTimeout() {
        assertThrows(
                IllegalArgumentException.class,
                () -> config.ollamaEmbeddingModel(
                        "http://localhost:11434",
                        "nomic-embed-text:latest",
                        768, -1, 60, ""
                )
        );
    }

    @Test
    void shouldRejectZeroReadTimeout() {
        assertThrows(
                IllegalArgumentException.class,
                () -> config.ollamaEmbeddingModel(
                        "http://localhost:11434",
                        "nomic-embed-text:latest",
                        768, 15, 0, ""
                )
        );
    }

    @Test
    void shouldRejectNegativeReadTimeout() {
        assertThrows(
                IllegalArgumentException.class,
                () -> config.ollamaEmbeddingModel(
                        "http://localhost:11434",
                        "nomic-embed-text:latest",
                        768, 15, -1, ""
                )
        );
    }

    @Test
    void shouldCreateEmbeddingModelWithPositiveTimeouts() {
        assertNotNull(
                config.ollamaEmbeddingModel(
                        "http://localhost:11434",
                        "nomic-embed-text:latest",
                        768, 15, 60, ""
                )
        );
        assertNotNull(
                config.ollamaEmbeddingModel(
                        "http://localhost:11434",
                        "nomic-embed-text:latest",
                        768, 15, 60, null
                )
        );
    }

    @Test
    void shouldEnforceReadTimeoutAgainstDelayedLocalOllamaResponse()
            throws Exception {

        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        String vector = String.join(
                ",",
                Collections.nCopies(768, "0.1")
        );

        String response = """
                {
                  "model": "nomic-embed-text:latest",
                  "embeddings": [[%s]],
                  "total_duration": 1000,
                  "load_duration": 100,
                  "prompt_eval_count": 1
                }
                """.formatted(vector);

        server.createContext("/api/embed", exchange -> {
            try {
                exchange.getRequestBody().readAllBytes();
                Thread.sleep(2500);

                byte[] body = response.getBytes(StandardCharsets.UTF_8);

                exchange.getResponseHeaders().set(
                        "Content-Type",
                        "application/json"
                );

                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
            catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            catch (java.io.IOException ignored) {
                // The client may close the connection after its read timeout.
            }
            finally {
                exchange.close();
            }
        });

        server.start();

        int port = server.getAddress().getPort();

        OllamaEmbeddingModel model = config.ollamaEmbeddingModel(
                "http://127.0.0.1:" + port,
                "nomic-embed-text:latest",
                768,
                2,
                1, ""
        );

        assertThrows(
                RuntimeException.class,
                () -> model.embed("Local read timeout verification")
        );
    }

    @Test
    void shouldRecoverWhenOllamaReturnsAfterTemporaryServerFailure()
            throws Exception {

        AtomicBoolean unavailable = new AtomicBoolean(true);

        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        server.createContext("/api/embed", exchange -> {
            try {
                exchange.getRequestBody().readAllBytes();

                if (unavailable.get()) {
                    byte[] error = """
                            {"error":"Temporary Ollama service unavailable"}
                            """.getBytes(StandardCharsets.UTF_8);

                    exchange.getResponseHeaders().set(
                            "Content-Type",
                            "application/json"
                    );

                    exchange.sendResponseHeaders(503, error.length);
                    exchange.getResponseBody().write(error);
                    return;
                }

                byte[] body = validEmbeddingResponse();

                exchange.getResponseHeaders().set(
                        "Content-Type",
                        "application/json"
                );

                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
            finally {
                exchange.close();
            }
        });

        server.start();

        OllamaEmbeddingModel model = config.ollamaEmbeddingModel(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "nomic-embed-text:latest",
                768,
                2,
                5, ""
        );

        assertThrows(
                RuntimeException.class,
                () -> model.embed("Temporary service failure test")
        );

        unavailable.set(false);

        float[] recovered = model.embed("Ollama recovery test");

        assertNotNull(recovered);
        assertEquals(768, recovered.length);

        for (float value : recovered) {
            assertTrue(Float.isFinite(value));
        }
    }

    @Test
    void shouldHandleConnectionRefusedWhenOllamaIsUnavailable()
            throws Exception {

        int unavailablePort;

        try (ServerSocket socket = new ServerSocket(0)) {
            unavailablePort = socket.getLocalPort();
        }

        OllamaEmbeddingModel model = config.ollamaEmbeddingModel(
                "http://127.0.0.1:" + unavailablePort,
                "nomic-embed-text:latest",
                768,
                2,
                2, ""
        );

        assertThrows(
                RuntimeException.class,
                () -> model.embed("Connection refused test")
        );
    }

    @Test
    void shouldSendBearerTokenWhenApiKeyIsConfigured() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/embed", exchange -> {
            try {
                exchange.getRequestBody().readAllBytes();
                authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));

                byte[] body = validEmbeddingResponse();
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            } finally {
                exchange.close();
            }
        });
        server.start();

        OllamaEmbeddingModel model = config.ollamaEmbeddingModel(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "nomic-embed-text:latest",
                768,
                2,
                5,
                "test-key"
        );

        float[] embedding = model.embed("Bearer authentication test");

        assertNotNull(embedding);
        assertEquals(768, embedding.length);
        assertEquals("Bearer test-key", authorization.get());
    }

    @Test
    void shouldOmitAuthorizationWhenApiKeyIsBlank() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/embed", exchange -> {
            try {
                exchange.getRequestBody().readAllBytes();
                authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));

                byte[] body = validEmbeddingResponse();
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            } finally {
                exchange.close();
            }
        });
        server.start();

        OllamaEmbeddingModel model = config.ollamaEmbeddingModel(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "nomic-embed-text:latest",
                768,
                2,
                5,
                ""
        );

        float[] embedding = model.embed("Blank API key test");

        assertNotNull(embedding);
        assertEquals(768, embedding.length);
        assertNull(authorization.get());
    }

    private byte[] validEmbeddingResponse() {
        String vector = String.join(
                ",",
                Collections.nCopies(768, "0.1")
        );

        String response = """
                {
                  "model": "nomic-embed-text:latest",
                  "embeddings": [[%s]],
                  "total_duration": 1000,
                  "load_duration": 100,
                  "prompt_eval_count": 1
                }
                """.formatted(vector);

        return response.getBytes(StandardCharsets.UTF_8);
    }
}