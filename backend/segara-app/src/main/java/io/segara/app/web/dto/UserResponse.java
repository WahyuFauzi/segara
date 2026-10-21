package io.segara.app.web.dto;

import io.segara.domain.identity.User;

public record UserResponse(
        String id,
        String tenantId,
        String username,
        String role,
        boolean active) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.id().value().toString(),
                user.tenantId().value().toString(),
                user.username(),
                user.role().name(),
                user.active());
    }
}
