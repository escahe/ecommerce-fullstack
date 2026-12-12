-- Public identifier of a user: the only id that leaves the server (token subject,
-- API). The bigint primary key stays internal, so responses do not reveal how many
-- users exist or let anyone guess other ids.
alter table users add column public_id uuid;
update users set public_id = gen_random_uuid() where public_id is null;
alter table users
    alter column public_id set not null,
    -- The application sets it; the default covers rows inserted with plain SQL.
    alter column public_id set default gen_random_uuid(),
    add constraint uk_users_public_id unique (public_id);
