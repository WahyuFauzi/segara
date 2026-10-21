package io.segara.core.support;

import io.segara.core.port.AuthPrincipal;
import io.segara.core.port.TokenService;
import io.segara.domain.identity.User;

public class FakeTokenService implements TokenService {

    public static final String TOKEN_PREFIX = "token-for-";
    public static final long TTL_SECONDS = 3600;

    @Override
    public String issue(User user) {
        return TOKEN_PREFIX + user.username();
    }

    @Override
    public AuthPrincipal validate(String token) {
        throw new UnsupportedOperationException("not needed in use-case tests");
    }

    @Override
    public long expiresInSeconds() {
        return TTL_SECONDS;
    }
}
