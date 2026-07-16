-- Phase 1 baseline. Migrations are append-only: once merged, this file is immutable
-- forever. Fix forward with a new version, never by editing this one.

-- gen_random_uuid() is built into PostgreSQL since version 13; no extension required.

create table audit_log (
                           id           uuid primary key default gen_random_uuid(),
                           occurred_at  timestamptz not null default now(),
                           actor        varchar(120) not null,
                           action       varchar(120) not null,
                           entity_type  varchar(120) not null,
                           entity_id    varchar(120) not null,
                           request_id   varchar(64),
                           details      jsonb
);

create index idx_audit_log_entity on audit_log (entity_type, entity_id);
create index idx_audit_log_occurred_at on audit_log (occurred_at);

-- Lock table for ShedLock. The table ships now so the schema is settled; the ShedLock
-- library arrives with the first scheduled job in a later phase.
create table shedlock (
                          name        varchar(64) primary key,
                          lock_until  timestamptz not null,
                          locked_at   timestamptz not null,
                          locked_by   varchar(255) not null
);
