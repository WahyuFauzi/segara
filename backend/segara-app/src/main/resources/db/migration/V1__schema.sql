-- Segara core treasury schema.
-- Every table is tenant-scoped. Balances are intentionally not stored; they
-- are derived by aggregating ledger_lines.

create table accounts (
    id            uuid primary key,
    tenant_id     uuid                     not null,
    name          varchar(255)             not null,
    account_type  varchar(32)              not null,
    asset_code    varchar(16)              not null,
    asset_scale   integer                  not null,
    created_at    timestamptz              not null
);

create index idx_accounts_tenant on accounts (tenant_id);

create table journal_entries (
    id           uuid primary key,
    tenant_id    uuid          not null,
    description  varchar(255)  not null,
    reference    varchar(255),
    posted_at    timestamptz   not null
);

create index idx_journal_entries_tenant_posted
    on journal_entries (tenant_id, posted_at desc);

create table ledger_lines (
    id                uuid primary key,
    journal_entry_id  uuid            not null references journal_entries (id) on delete cascade,
    tenant_id         uuid            not null,
    account_id        uuid            not null,
    amount            numeric(38, 8)  not null,
    asset_code        varchar(16)     not null,
    asset_scale       integer         not null,
    line_index        integer         not null
);

create index idx_ledger_lines_account
    on ledger_lines (tenant_id, account_id);
create index idx_ledger_lines_entry
    on ledger_lines (journal_entry_id);

create table payments (
    id                      uuid primary key,
    tenant_id               uuid            not null,
    source_account_id       uuid            not null,
    destination_account_id  uuid            not null,
    amount                  numeric(38, 8)  not null,
    asset_code              varchar(16)     not null,
    asset_scale             integer         not null,
    reference               varchar(255),
    idempotency_key         varchar(255)    not null,
    initiated_by            uuid            not null,
    approved_by             uuid,
    rejected_by             uuid,
    status                  varchar(32)     not null,
    created_at              timestamptz     not null,
    updated_at              timestamptz     not null,
    constraint uk_payments_tenant_idempotency unique (tenant_id, idempotency_key)
);

create index idx_payments_tenant_created
    on payments (tenant_id, created_at desc);

create table idempotency_keys (
    id                uuid primary key,
    tenant_id         uuid          not null,
    idempotency_key   varchar(255)  not null,
    request_hash      varchar(64)   not null,
    resource_type     varchar(64)   not null,
    resource_id       varchar(64)   not null,
    created_at        timestamptz   not null,
    constraint uk_idempotency_tenant_key unique (tenant_id, idempotency_key)
);

create table outbox (
    id              uuid primary key,
    aggregate_type  varchar(64)   not null,
    aggregate_id    varchar(64)   not null,
    event_type      varchar(128)  not null,
    payload         text          not null,
    created_at      timestamptz   not null,
    published_at    timestamptz
);

create index idx_outbox_unpublished
    on outbox (created_at)
    where published_at is null;
