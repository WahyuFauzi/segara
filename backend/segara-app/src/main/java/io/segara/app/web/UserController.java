package io.segara.app.web;

import io.segara.app.web.dto.UserResponse;
import io.segara.core.usecase.auth.CreateUser;
import io.segara.core.usecase.auth.CreateUserCommand;
import io.segara.domain.identity.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/users")
public class UserController {

    private final CreateUser createUser;
    private final RequestIdentityResolver identity;

    public UserController(CreateUser createUser, RequestIdentityResolver identity) {
        this.createUser = createUser;
        this.identity = identity;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return UserResponse.from(createUser.execute(new CreateUserCommand(
                identity.tenantId(),
                request.username(),
                request.password(),
                request.role())));
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 64) String username,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotNull Role role) {
    }
}
