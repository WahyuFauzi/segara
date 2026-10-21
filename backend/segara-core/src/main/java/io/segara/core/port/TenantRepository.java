package io.segara.core.port;

import io.segara.domain.common.TenantId;
import io.segara.domain.identity.Tenant;

import java.util.Optional;

public interface TenantRepository {

    Tenant save(Tenant tenant);

    Optional<Tenant> findById(TenantId tenantId);
}
