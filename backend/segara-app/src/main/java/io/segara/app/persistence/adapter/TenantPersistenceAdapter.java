package io.segara.app.persistence.adapter;

import io.segara.app.persistence.entity.TenantEntity;
import io.segara.app.persistence.repository.TenantJpaRepository;
import io.segara.core.port.TenantRepository;
import io.segara.domain.common.TenantId;
import io.segara.domain.identity.Tenant;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class TenantPersistenceAdapter implements TenantRepository {

    private final TenantJpaRepository repository;

    public TenantPersistenceAdapter(TenantJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Tenant save(Tenant tenant) {
        return repository.save(TenantEntity.from(tenant)).toDomain();
    }

    @Override
    public Optional<Tenant> findById(TenantId tenantId) {
        return repository.findById(tenantId.value())
                .map(TenantEntity::toDomain);
    }
}
