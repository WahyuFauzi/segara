package io.segara.core.port;

import io.segara.domain.identity.User;

/**
 * Issues and validates access tokens. The core only knows the seam; JWT
 * signing/parsing is an application-layer concern.
 */
public interface TokenService {

    String issue(User user);

    AuthPrincipal validate(String token);

    long expiresInSeconds();
}
