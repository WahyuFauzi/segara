-- Reconciliation schema: imported bank statements and reconciliation runs.
-- Results (unmatched lines and breaks) are stored as portable JSON text, the
-- same convention as the outbox payload, so H2 and Postgres share one mapping.

create table bank_statements (
    id              uuid primary key,
    tenant_id       uuid                     not null,
    account_id      uuid                     not null,
    asset_code      varchar(16)              not null,
    asset_scale     integer                  not null,
    period_start    date                     not null,
    period_end      date                     not null,
    opening_balance numeric(38, 8)           not null,
    status          varchar(32)              not null,
    source_filename varchar(255),
    imported_at     timestamp with time zone not null
);

create index idx_bank_statements_tenant_imported
    on bank_statements (tenant_id, imported_at desc);
create index idx_bank_statements_account
    on bank_statements (tenant_id, account_id);

create table statement_lines (
    id          uuid primary key,
    statement_id uuid            not null references bank_statements (id) on delete cascade,
    tenant_id   uuid             not null,
    line_index  integer          not null,
    line_date   date             not null,
    reference   varchar(255),
    amount      numeric(38, 8)   not null,
    asset_code  varchar(16)      not null,
    asset_scale integer          not null,
    description varchar(1024)
);

create index idx_statement_lines_statement
    on statement_lines (statement_id, line_index);
create index idx_statement_lines_tenant_account
    on statement_lines (tenant_id, reference);

create table reconciliation_runs (
    id                        uuid primary key,
    tenant_id                 uuid                     not null,
    account_id                uuid                     not null,
    statement_id              uuid                     not null references bank_statements (id) on delete cascade,
    asset_code                varchar(16)              not null,
    asset_scale               integer                  not null,
    period_start              date                     not null,
    period_end                date                     not null,
    status                    varchar(32)              not null,
    matched_count             integer                  not null,
    unmatched_statement_count integer                  not null,
    unmatched_ledger_count    integer                  not null,
    break_count               integer                  not null,
    ledger_closing_balance    numeric(38, 8)           not null,
    statement_closing_balance numeric(38, 8)           not null,
    balanced                  boolean                  not null,
    result                    text                     not null,
    created_at                timestamp with time zone not null
);

create index idx_reconciliation_runs_tenant_created
    on reconciliation_runs (tenant_id, created_at desc);
create index idx_reconciliation_runs_statement
    on reconciliation_runs (statement_id);
