package io.segara.core.support;

import io.segara.core.port.IdempotencyStore;
import io.segara.core.port.StoredIdempotency;
import io.segara.domain.common.TenantId;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryIdempotencyStore implements IdempotencyStore {

    private final Map<String, StoredIdempotency> entries = new LinkedHashMap<>();

    @Override
    public Optional<StoredIdempotency> find(TenantId tenantId, String idempotencyKey) {
        return Optional.ofNullable(entries.get(key(tenantId, idempotencyKey)));
    }

    @Override
    public StoredIdempotency save(StoredIdempotency stored) {
        entries.put(key(stored.tenantId(), stored.idempotencyKey()), stored);
        return stored;
    }

    private String key(TenantId tenantId, String idempotencyKey) {
        return tenantId + "|" + idempotencyKey;
    }

    public int size() {
        return entries.size();
    }
}
