-- Demo users with the passwords documented in the README (BCrypt, strength 12):
--   admin@ecommerce.local     Admin123!demo
--   customer@ecommerce.local  Customer123!demo
-- Loaded only when db/demo is in spring.flyway.locations (dev and Docker), never in prod.

insert into users (role, email, password_hash, full_name, shipping_address, phone, created_at, updated_at)
select v.role, v.email, v.password_hash, v.full_name, v.shipping_address, v.phone, now(), now()
from (values
    ('ADMIN', 'admin@ecommerce.local', '$2a$12$nr53pNjLpLr7nmThdJND6u57Qkpm3TvnLwlfPeQt9cAoquwWl8i1W', 'Demo Admin', null, null),
    ('CUSTOMER', 'customer@ecommerce.local', '$2a$12$oMjhsznGZKmG56CSqjNIneug3z/3AjM/k17FE4hJQwKLOK7MEDkn2', 'Demo Customer', '123 Main Street, Springfield', '+1 555 0100')
) as v(role, email, password_hash, full_name, shipping_address, phone)
where not exists (select 1 from users u where u.email = v.email);
