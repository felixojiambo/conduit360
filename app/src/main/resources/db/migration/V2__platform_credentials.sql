-- Envelope-encrypted platform credentials. Nothing in this table is plaintext: ciphertext
-- is sealed by a per-row data key, and dek_wrapped is that key sealed by the master key,
-- which never reaches the database.
create table platform_credentials (
    id           uuid primary key default gen_random_uuid(),
    name         varchar(120) unique not null,
    ciphertext   bytea not null,
    dek_wrapped  bytea not null,
    iv           bytea not null,
    created_at   timestamptz not null default now(),
    updated_at   timestamptz
);
