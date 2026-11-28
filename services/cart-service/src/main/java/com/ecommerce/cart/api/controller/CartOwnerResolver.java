package com.ecommerce.cart.api.controller;

import com.ecommerce.cart.domain.exception.CartIdentityMissingException;
import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.common.security.SecurityUserExtractor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Resolves the active {@link CartOwner} from an authenticated JWT or fallback {@code X-Guest-Token} header.
 */
final class CartOwnerResolver {

    static final String GUEST_TOKEN_HEADER = "X-Guest-Token";

    private CartOwnerResolver() {
    }

    static CartOwner resolve(Authentication authentication, String guestToken) {
        if (isJwtAuthenticated(authentication)) {
            return CartOwner.user(SecurityUserExtractor.from(authentication).userId());
        }
        if (guestToken != null && !guestToken.isBlank()) {
            return CartOwner.guest(guestToken);
        }
        throw new CartIdentityMissingException();
    }

    private static boolean isJwtAuthenticated(Authentication authentication) {
        return authentication instanceof JwtAuthenticationToken
                || (authentication != null && authentication.getPrincipal() instanceof Jwt);
    }
}
