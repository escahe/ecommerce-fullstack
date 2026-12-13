-- Public identifier of an order, used in the API (/api/orders/{id}). The bigint
-- primary key stays internal, so order ids do not reveal sales volume and cannot
-- be enumerated.
alter table orders add column public_id uuid;
update orders set public_id = gen_random_uuid() where public_id is null;
alter table orders
    alter column public_id set not null,
    alter column public_id set default gen_random_uuid(),
    add constraint uk_orders_public_id unique (public_id);
