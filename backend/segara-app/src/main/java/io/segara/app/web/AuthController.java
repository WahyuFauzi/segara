package io.segara.app.web;

import io.segara.app.web.dto.LoginResponse;
import io.segara.app.web.dto.UserResponse;
import io.segara.core.usecase.auth.Authenticate;
import io.segara.core.usecase.auth.GetUser;
import io.segara.core.usecase.auth.LoginCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/auth")
public class AuthController {

    private final Authenticate authenticate;
    private final GetUser getUser;
    private final RequestIdentityResolver identity;

    public AuthController(
            Authenticate authenticate,
            GetUser getUser,
            RequestIdentityResolver identity) {
        this.authenticate = authenticate;
        this.getUser = getUser;
        this.identity = identity;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return LoginResponse.from(authenticate.execute(
                new LoginCommand(request.username(), request.password())));
    }

    @GetMapping("/me")
    public UserResponse me() {
        return UserResponse.from(getUser.execute(
                identity.tenantId(), identity.userId()));
    }

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password) {
    }
}
