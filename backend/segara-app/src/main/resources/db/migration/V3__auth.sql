-- Authentication and RBAC: tenants + users.
-- Passwords are BCrypt hashes only; plaintext is never stored.
-- Seed credentials (development/demo):
--   admin   / admin123   (ADMIN)
--   maker   / maker123   (MAKER)
--   checker / checker123 (CHECKER)
-- Change these before any non-local deployment.

create table tenants (
    id         uuid                     primary key,
    name       varchar(255)             not null,
    created_at timestamp with time zone not null
);

create table users (
    id            uuid                     primary key,
    tenant_id     uuid                     not null references tenants (id),
    username      varchar(64)              not null,
    password_hash varchar(255)             not null,
    role          varchar(16)              not null,
    active        boolean                  not null,
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone not null,
    constraint uk_users_username unique (username)
);

create index idx_users_tenant on users (tenant_id);

insert into tenants (id, name, created_at) values
    ('00000000-0000-0000-0000-000000000001',
     'Segara Demo',
     '2026-10-19T00:00:00Z');

insert into users
    (id, tenant_id, username, password_hash, role, active, created_at, updated_at)
values
    ('33333333-3333-3333-3333-333333333333',
     '00000000-0000-0000-0000-000000000001',
     'admin',
     '$2a$10$y7gFCm4PaacO0nMKhPYj4uhD15kzEnId5YEr4WaLjTPLzeSKdK9yi',
     'ADMIN',
     true,
     '2026-10-19T00:00:00Z',
     '2026-10-19T00:00:00Z'),
    ('11111111-1111-1111-1111-111111111111',
     '00000000-0000-0000-0000-000000000001',
     'maker',
     '$2a$10$GRzGQhozWFf1dy4MUvriSewOsmSqo0.JsmTasVg5.QnCOXkzi4zCy',
     'MAKER',
     true,
     '2026-10-19T00:00:00Z',
     '2026-10-19T00:00:00Z'),
    ('22222222-2222-2222-2222-222222222222',
     '00000000-0000-0000-0000-000000000001',
     'checker',
     '$2a$10$uH91XPC0niabde7K1AcwFOhEPBXwndKxsGbep1wr3BhZZ.2eorqyK',
     'CHECKER',
     true,
     '2026-10-19T00:00:00Z',
     '2026-10-19T00:00:00Z');
