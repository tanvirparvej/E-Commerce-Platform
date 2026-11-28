package com.ecommerce.auth.application.query;

import com.ecommerce.auth.infrastructure.security.RsaKeyProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Query handler returning the public RSA JWKSet JSON object for OAuth2 Resource Server verification.
 */
@Service
public class GetJwksQueryHandler {

    private final RsaKeyProvider rsaKeyProvider;

    public GetJwksQueryHandler(RsaKeyProvider rsaKeyProvider) {
        this.rsaKeyProvider = rsaKeyProvider;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> handle(GetJwksQuery query) {
        return rsaKeyProvider.getPublicJwkSetJson();
    }
}
