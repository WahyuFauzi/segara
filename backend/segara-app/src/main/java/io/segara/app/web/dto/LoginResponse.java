package io.segara.app.web.dto;

import io.segara.core.usecase.auth.LoginResult;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        UserResponse user) {

    public static LoginResponse from(LoginResult result) {
        return new LoginResponse(
                result.token(),
                result.tokenType(),
                result.expiresInSeconds(),
                UserResponse.from(result.user()));
    }
}
