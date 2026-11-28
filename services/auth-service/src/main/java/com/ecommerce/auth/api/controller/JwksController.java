package com.ecommerce.auth.api.controller;

import com.ecommerce.auth.application.query.GetJwksQuery;
import com.ecommerce.auth.application.query.GetJwksQueryHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Exposes the RSA public JWKSet at /.well-known/jwks.json for downstream JWT verification.
 */
@RestController
@Tag(name = "JWKS", description = "Public RSA JSON Web Key Set")
public class JwksController {

    private final GetJwksQueryHandler getJwksQueryHandler;

    public JwksController(GetJwksQueryHandler getJwksQueryHandler) {
        this.getJwksQueryHandler = getJwksQueryHandler;
    }

    @GetMapping(value = "/.well-known/jwks.json", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get RSA public JSON Web Key Set")
    public Map<String, Object> jwks() {
        return getJwksQueryHandler.handle(new GetJwksQuery());
    }
}
