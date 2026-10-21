package io.segara.core.port;

import io.segara.domain.common.TenantId;

import java.util.Optional;

public interface IdempotencyStore {

    Optional<StoredIdempotency> find(TenantId tenantId, String idempotencyKey);

    StoredIdempotency save(StoredIdempotency stored);
}
