package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class JwtConfigTest {

    private JwtConfig configuration;
    private String validSecret;

    @BeforeEach
    void setUp() {
        configuration = new JwtConfig();

        byte[] secretBytes = new byte[32];
        Arrays.fill(secretBytes, (byte) 42);
        validSecret = Base64.getEncoder().encodeToString(secretBytes);
    }

    @Test
    void shouldCreateHmacSha256SecretFromValidBase64() {
        SecretKey secretKey = configuration.jwtSecretKey(validSecret);

        assertNotNull(secretKey);
        assertEquals("HmacSHA256", secretKey.getAlgorithm());
        assertEquals(32, secretKey.getEncoded().length);
    }

    @Test
    void shouldRejectMissingOrBlankSecret() {
        assertThrows(IllegalStateException.class,
                () -> configuration.jwtSecretKey(""));

        assertThrows(IllegalStateException.class,
                () -> configuration.jwtSecretKey("   "));
    }

    @Test
    void shouldRejectMalformedBase64Secret() {
        assertThrows(IllegalStateException.class,
                () -> configuration.jwtSecretKey("not-valid-base64!"));
    }

    @Test
    void shouldRejectSecretShorterThanThirtyTwoBytes() {
        byte[] shortSecret = new byte[31];
        String encoded = Base64.getEncoder().encodeToString(shortSecret);

        assertThrows(IllegalStateException.class,
                () -> configuration.jwtSecretKey(encoded));
    }

    @Test
    void shouldSignAndDecodeJwtAndRejectDifferentSigningKey() {
        SecretKey secretKey = configuration.jwtSecretKey(validSecret);

        JwtEncoder encoder = configuration.jwtEncoder(secretKey);
        JwtDecoder decoder = configuration.jwtDecoder(secretKey);

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("enterprise-rag-document-assistant")
                .subject("jwt-test@example.com")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("roles", Arrays.asList("USER"))
                .build();

        JwsHeader headers = JwsHeader.with(MacAlgorithm.HS256).build();

        String token = encoder.encode(
                JwtEncoderParameters.from(headers, claims)
        ).getTokenValue();

        assertNotNull(token);
        assertFalse(token.isBlank());

        Jwt decoded = decoder.decode(token);

        assertEquals("enterprise-rag-document-assistant",
                decoded.getClaim("iss"));
        assertEquals("jwt-test@example.com", decoded.getSubject());
        assertEquals(Arrays.asList("USER"), decoded.getClaim("roles"));
        assertNotNull(decoded.getIssuedAt());
        assertNotNull(decoded.getExpiresAt());

        byte[] differentSecretBytes = new byte[32];
        Arrays.fill(differentSecretBytes, (byte) 17);

        String differentSecret = Base64.getEncoder()
                .encodeToString(differentSecretBytes);

        SecretKey differentKey =
                configuration.jwtSecretKey(differentSecret);

        JwtDecoder differentDecoder =
                configuration.jwtDecoder(differentKey);

        assertThrows(JwtException.class,
                () -> differentDecoder.decode(token));
    }

    @Test
    void shouldRejectExpiredJwtToken() {
        SecretKey secretKey = configuration.jwtSecretKey(validSecret);

        JwtEncoder encoder = configuration.jwtEncoder(secretKey);
        JwtDecoder decoder = configuration.jwtDecoder(secretKey);

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("enterprise-rag-document-assistant")
                .subject("expired-test@example.com")
                .issuedAt(now.minusSeconds(600))
                .expiresAt(now.minusSeconds(300))
                .claim("roles", Arrays.asList("USER"))
                .build();

        String token = encoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        claims
                )
        ).getTokenValue();

        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void shouldRejectTamperedJwtSignature() {
        SecretKey secretKey = configuration.jwtSecretKey(validSecret);

        JwtEncoder encoder = configuration.jwtEncoder(secretKey);
        JwtDecoder decoder = configuration.jwtDecoder(secretKey);

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("enterprise-rag-document-assistant")
                .subject("tampered-test@example.com")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("roles", Arrays.asList("USER"))
                .build();

        String token = encoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        claims
                )
        ).getTokenValue();

        String[] parts = token.split("\\.");
        assertEquals(3, parts.length);

        String signature = parts[2];
        String replacement = signature.startsWith("A") ? "B" : "A";

        parts[2] = replacement + signature.substring(1);
        String tamperedToken = String.join(".", parts);

        assertThrows(JwtException.class,
                () -> decoder.decode(tamperedToken));
    }

    @Test
    void shouldRejectUnsupportedSigningAlgorithm() {
        byte[] strongSecretBytes = new byte[64];
        Arrays.fill(strongSecretBytes, (byte) 42);

        String strongSecret = Base64.getEncoder()
                .encodeToString(strongSecretBytes);

        SecretKey secretKey = configuration.jwtSecretKey(strongSecret);

        JwtEncoder encoder = configuration.jwtEncoder(secretKey);
        JwtDecoder decoder = configuration.jwtDecoder(secretKey);

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("enterprise-rag-document-assistant")
                .subject("algorithm-test@example.com")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("roles", Arrays.asList("USER"))
                .build();

        String token = encoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS512).build(),
                        claims
                )
        ).getTokenValue();

        assertThrows(JwtException.class,
                () -> decoder.decode(token));
    }

    @Test
    void shouldRejectJwtWithWrongIssuer() {
        SecretKey secretKey = configuration.jwtSecretKey(validSecret);

        JwtEncoder encoder = configuration.jwtEncoder(secretKey);
        JwtDecoder decoder = configuration.jwtDecoder(secretKey);

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("wrong-issuer")
                .subject("wrong-issuer@example.com")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("roles", Arrays.asList("USER"))
                .build();

        String token = encoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        claims
                )
        ).getTokenValue();

        assertThrows(JwtException.class,
                () -> decoder.decode(token));
    }
}