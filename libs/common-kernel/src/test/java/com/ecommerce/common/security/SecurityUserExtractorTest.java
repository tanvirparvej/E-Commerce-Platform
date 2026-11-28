package com.ecommerce.common.security;

import com.ecommerce.common.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityUserExtractorTest {

    @Test
    void extractsUserIdEmailAndRolesFromJwtAuthenticationToken() {
        UUID userId = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("token-value")
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("email", "tanvir@example.com")
                .claim("roles", List.of("ROLE_CUSTOMER", "ROLE_ADMIN"))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .build();

        SecurityUser user = SecurityUserExtractor.from(new JwtAuthenticationToken(jwt));

        assertThat(user.userId()).isEqualTo(userId);
        assertThat(user.email()).isEqualTo("tanvir@example.com");
        assertThat(user.roles()).containsExactlyInAnyOrder("ROLE_CUSTOMER", "ROLE_ADMIN");
        assertThat(user.hasRole("ROLE_ADMIN")).isTrue();
    }

    @Test
    void rejectsNonUuidSubject() {
        Jwt jwt = Jwt.withTokenValue("token-value")
                .header("alg", "RS256")
                .subject("not-a-uuid")
                .build();

        assertThatThrownBy(() -> SecurityUserExtractor.from(jwt))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("UUID");
    }
}
