-- Bulk CSV payment batches.
-- A batch records the uploaded file and one row per payment instruction. The
-- payments themselves remain normal rows in the payments table (same
-- maker-checker flow); a successful line stores the resulting payment id.
--
-- Written to work on both PostgreSQL and H2 in PostgreSQL compatibility mode.

create table payment_batches (
    id                uuid                     primary key,
    tenant_id         uuid                     not null,
    file_name         varchar(255)             not null,
    source_account_id uuid                     not null,
    uploaded_by       uuid                     not null,
    status            varchar(32)              not null,
    created_at        timestamp with time zone not null,
    updated_at        timestamp with time zone not null
);

create index idx_payment_batches_tenant_created
    on payment_batches (tenant_id, created_at desc);

create table payment_batch_lines (
    id                    uuid           primary key,
    batch_id              uuid           not null references payment_batches (id) on delete cascade,
    tenant_id             uuid           not null,
    row_index             integer        not null,
    destination_account_id uuid,
    amount                numeric(38, 8),
    description           varchar(1024),
    status                varchar(32)    not null,
    payment_id            uuid,
    error                 varchar(1000),
    constraint uk_payment_batch_lines_batch_row unique (batch_id, row_index)
);

create index idx_payment_batch_lines_batch
    on payment_batch_lines (batch_id, row_index);
create index idx_payment_batch_lines_payment
    on payment_batch_lines (tenant_id, payment_id);
