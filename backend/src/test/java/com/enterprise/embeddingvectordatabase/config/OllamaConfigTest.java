package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;
import org.springframework.ai.model.ollama.autoconfigure.OllamaConnectionDetails;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OllamaConfigTest {

    private final OllamaConfig ollamaConfig = new OllamaConfig();

    @Test
    void shouldNormalizeBaseUrlWithTrailingApi() {
        OllamaConnectionDetails details =
                ollamaConfig.ollamaConnectionDetails("https://ollama.com/api");
        assertEquals("https://ollama.com", details.getBaseUrl());
    }

    @Test
    void shouldNormalizeBaseUrlWithTrailingApiSlash() {
        OllamaConnectionDetails details =
                ollamaConfig.ollamaConnectionDetails("https://ollama.com/api/");
        assertEquals("https://ollama.com", details.getBaseUrl());
    }

    @Test
    void shouldKeepBaseUrlWithoutApiSuffix() {
        OllamaConnectionDetails details =
                ollamaConfig.ollamaConnectionDetails("http://localhost:11434/");
        assertEquals("http://localhost:11434", details.getBaseUrl());
    }

    @Test
    void shouldCreateRestAndWebClientCustomizers() {
        assertNotNull(ollamaConfig.ollamaRestClientCustomizer("test-key", 15, 60));
        assertNotNull(ollamaConfig.ollamaRestClientCustomizer("", 15, 60));
        assertNotNull(ollamaConfig.ollamaWebClientCustomizer("test-key"));
        assertNotNull(ollamaConfig.ollamaWebClientCustomizer(""));
    }

    @Test
    void shouldRejectZeroCloudConnectTimeout() {
        assertThrows(IllegalArgumentException.class,
                () -> ollamaConfig.ollamaRestClientCustomizer("test-key", 0, 60));
    }

    @Test
    void shouldRejectNegativeCloudConnectTimeout() {
        assertThrows(IllegalArgumentException.class,
                () -> ollamaConfig.ollamaRestClientCustomizer("test-key", -1, 60));
    }

    @Test
    void shouldRejectZeroCloudReadTimeout() {
        assertThrows(IllegalArgumentException.class,
                () -> ollamaConfig.ollamaRestClientCustomizer("test-key", 15, 0));
    }

    @Test
    void shouldRejectNegativeCloudReadTimeout() {
        assertThrows(IllegalArgumentException.class,
                () -> ollamaConfig.ollamaRestClientCustomizer("test-key", 15, -1));
    }

    @Test
    void shouldSendBearerTokenThroughRestClient() {
        var builder = org.springframework.web.client.RestClient.builder()
                .baseUrl("https://ollama.example");

        ollamaConfig.ollamaRestClientCustomizer(
                "test-key", 15, 60
        ).customize(builder);

        MockRestServiceServer mockServer =
                MockRestServiceServer.bindTo(builder).build();

        mockServer.expect(requestTo("https://ollama.example/test"))
                .andExpect(header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer test-key"
                ))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        String response = builder.build()
                .get()
                .uri("/test")
                .retrieve()
                .body(String.class);

        assertEquals("ok", response);
        mockServer.verify();
    }

    @Test
    void shouldNotSendBearerTokenThroughRestClientWhenKeyIsEmpty() {
        var builder = org.springframework.web.client.RestClient.builder()
                .baseUrl("https://ollama.example");

        ollamaConfig.ollamaRestClientCustomizer(
                "", 15, 60
        ).customize(builder);

        MockRestServiceServer mockServer =
                MockRestServiceServer.bindTo(builder).build();

        mockServer.expect(requestTo("https://ollama.example/test"))
                .andRespond(request -> {
                    assertEquals(
                            null,
                            request.getHeaders().getFirst(
                                    HttpHeaders.AUTHORIZATION
                            )
                    );
                    return withSuccess("ok", MediaType.TEXT_PLAIN)
                            .createResponse(request);
                });

        builder.build()
                .get()
                .uri("/test")
                .retrieve()
                .body(String.class);

        mockServer.verify();
    }

    @Test
    void shouldSendBearerTokenThroughWebClient() {
        AtomicReference<String> authorization = new AtomicReference<>();

        WebClient.Builder builder = WebClient.builder()
                .exchangeFunction(request -> {
                    authorization.set(
                            request.headers().getFirst(
                                    HttpHeaders.AUTHORIZATION
                            )
                    );
                    return Mono.just(
                            ClientResponse.create(HttpStatus.OK)
                                    .body("ok")
                                    .build()
                    );
                });

        ollamaConfig.ollamaWebClientCustomizer("test-key")
                .customize(builder);

        String response = builder.build()
                .get()
                .uri("https://ollama.example/test")
                .retrieve()
                .bodyToMono(String.class)
                .block();

        assertEquals("Bearer test-key", authorization.get());
        assertEquals("ok", response);
    }

    @Test
    void shouldNotSendBearerTokenThroughWebClientWhenKeyIsEmpty() {
        AtomicReference<String> authorization = new AtomicReference<>();

        WebClient.Builder builder = WebClient.builder()
                .exchangeFunction(request -> {
                    authorization.set(
                            request.headers().getFirst(
                                    HttpHeaders.AUTHORIZATION
                            )
                    );
                    return Mono.just(
                            ClientResponse.create(HttpStatus.OK)
                                    .body("ok")
                                    .build()
                    );
                });

        ollamaConfig.ollamaWebClientCustomizer("")
                .customize(builder);

        builder.build()
                .get()
                .uri("https://ollama.example/test")
                .retrieve()
                .bodyToMono(String.class)
                .block();

        assertEquals(null, authorization.get());
    }

    @Test
    void shouldFallbackToDefaultCloudUrlAndHandleNullApiKeys() {
        assertEquals("https://ollama.com", ollamaConfig.ollamaConnectionDetails(null).getBaseUrl());
        assertEquals("https://ollama.com", ollamaConfig.ollamaConnectionDetails("   ").getBaseUrl());
        assertNotNull(ollamaConfig.ollamaRestClientCustomizer(null, 15, 60));
        assertNotNull(ollamaConfig.ollamaWebClientCustomizer(null));
    }
}