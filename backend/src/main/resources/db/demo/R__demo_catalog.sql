-- Demo catalog. Loaded only when db/demo is in spring.flyway.locations (dev and Docker),
-- never in prod. Idempotent: rows that already exist are skipped.
-- Photos are from Unsplash (free to use under the Unsplash License), cropped to 3:2 by the CDN.

insert into categories (name, created_at, updated_at)
select v.name, now(), now()
from (values ('Electronics'), ('Books'), ('Home & Kitchen'), ('Sports & Outdoors'), ('Clothing')) as v(name)
where not exists (select 1 from categories c where c.name = v.name);

with demo (name, description, price, stock, photo, category) as (values
    ('Wireless Headphones', 'Over-ear Bluetooth headphones with active noise cancelling and 30-hour battery.', 129.99, 40, '1505740420928-5e560c06d30e', 'Electronics'),
    ('Mechanical Keyboard', 'Tenkeyless keyboard with hot-swappable switches and white backlight.', 89.50, 25, '1618384887929-16ec33fab9ef', 'Electronics'),
    ('4K Monitor 27"', '27-inch IPS monitor, 3840x2160, USB-C with 65 W power delivery.', 349.00, 12, '1593640408182-31c70c8268f5', 'Electronics'),
    ('USB-C Charger 65W', 'Compact GaN charger with two USB-C ports and one USB-A port.', 39.90, 100, '1583863788434-e58a36330cf0', 'Electronics'),
    ('Smartwatch', 'Fitness tracking, heart-rate monitor and 7-day battery life.', 199.00, 3, '1579586337278-3befd40fd17a', 'Electronics'),
    ('Clean Architecture', 'A craftsman''s guide to software structure and design.', 32.99, 30, '1497633762265-9d179a990aa6', 'Books'),
    ('Designing Data-Intensive Applications', 'The big ideas behind reliable, scalable and maintainable systems.', 45.00, 18, '1589998059171-988d887df646', 'Books'),
    ('Java Concurrency in Practice', 'Threads, locks and the Java memory model explained.', 41.50, 10, '1495446815901-a7297e633e8d', 'Books'),
    ('Domain-Driven Design', 'Tackling complexity in the heart of software.', 54.20, 7, '1532012197267-da84d127e765', 'Books'),
    ('Chef''s Knife 8"', 'High-carbon stainless steel blade with a full-tang handle.', 59.00, 22, '1596299085622-4f96269e5bc7', 'Home & Kitchen'),
    ('French Press', '1-litre borosilicate glass coffee press with a steel filter.', 24.95, 35, '1516036099991-c500723c2a11', 'Home & Kitchen'),
    ('Cast Iron Skillet', 'Pre-seasoned 12-inch skillet for stovetop and oven.', 34.00, 15, '1612477491914-a2f46ef8586e', 'Home & Kitchen'),
    ('Electric Kettle', '1.7-litre kettle with temperature control and keep-warm mode.', 49.99, 0, '1643114786355-ff9e52736eab', 'Home & Kitchen'),
    ('Yoga Mat', '6 mm non-slip mat with a carrying strap.', 27.00, 50, '1601925260368-ae2f83cf8b7f', 'Sports & Outdoors'),
    ('Running Shoes', 'Lightweight road running shoes with a cushioned midsole.', 110.00, 20, '1491553895911-0055eca6402d', 'Sports & Outdoors'),
    ('Camping Tent', 'Two-person waterproof tent, 2.1 kg.', 149.00, 6, '1504280390367-361c6d9f38f4', 'Sports & Outdoors'),
    ('Water Bottle', 'Insulated 750 ml stainless steel bottle.', 19.99, 80, '1602143407151-7111542de6e8', 'Sports & Outdoors'),
    ('Rain Jacket', 'Packable waterproof jacket with sealed seams.', 79.00, 14, '1527192250228-1ece59813102', 'Clothing'),
    ('Merino T-Shirt', 'Breathable merino wool t-shirt for everyday wear.', 45.00, 40, '1521572163474-6864f9cf17ab', 'Clothing'),
    ('Wool Socks (3 pack)', 'Cushioned hiking socks, merino blend.', 21.50, 60, '1582966772680-860e372bb558', 'Clothing')
),
v as (
    select d.name, d.description, d.price, d.stock, d.category,
           'https://images.unsplash.com/photo-' || d.photo || '?w=900&h=600&fit=crop&auto=format&q=80' as image_url
    from demo d
),
-- Databases created before the switch to Unsplash still hold random picsum.photos images.
-- Only those are replaced: an image an admin has changed is kept. The version goes up, so an
-- edit based on an older read fails with 409 instead of putting the old image back.
refreshed as (
    update products p set image_url = v.image_url, version = p.version + 1, updated_at = now()
    from v
    where p.name = v.name and p.image_url like 'https://picsum.photos/%'
    returning p.id
)
insert into products (name, description, price, stock, image_url, category_id, created_at, updated_at)
select v.name, v.description, v.price, v.stock, v.image_url, c.id, now(), now()
from v
join categories c on c.name = v.category
where not exists (select 1 from products p where p.name = v.name);
