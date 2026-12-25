package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class JwtAuthenticationConverterTest {

    private final JwtAuthenticationConverter converter =
            new SecurityConfig().jwtAuthenticationConverter();

    private Jwt createJwt(List<String> roles) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject("test@example.com")
                .claim("roles", roles)
                .build();
    }

    private Set<String> authorityNames(Jwt jwt) {
        return converter.convert(jwt)
                .getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }

    @Test
    void shouldConvertUserRoleToRoleUserAuthority() {
        Set<String> authorities = authorityNames(createJwt(List.of("USER")));

        assertEquals(Set.of("ROLE_USER", "FACTOR_BEARER"), authorities);
    }

    @Test
    void shouldConvertAdminRoleToRoleAdminAuthority() {
        Set<String> authorities = authorityNames(createJwt(List.of("ADMIN")));

        assertEquals(Set.of("ROLE_ADMIN", "FACTOR_BEARER"), authorities);
    }

    @Test
    void shouldConvertMultipleRolesToAuthorities() {
        Set<String> authorities =
                authorityNames(createJwt(List.of("USER", "ADMIN")));

        assertEquals(Set.of("ROLE_USER", "ROLE_ADMIN", "FACTOR_BEARER"), authorities);
    }
}