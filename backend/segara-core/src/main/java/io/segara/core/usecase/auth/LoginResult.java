package io.segara.core.usecase.auth;

import io.segara.domain.identity.User;

import java.util.Objects;

public record LoginResult(String token, String tokenType, long expiresInSeconds, User user) {

    public LoginResult {
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(tokenType, "token type");
        Objects.requireNonNull(user, "user");
    }
}
