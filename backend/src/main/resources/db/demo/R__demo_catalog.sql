-- Demo catalog. Loaded only when db/demo is in spring.flyway.locations (dev and Docker),
-- never in prod. Idempotent: rows that already exist are skipped.

insert into categories (name, created_at, updated_at)
select v.name, now(), now()
from (values ('Electronics'), ('Books'), ('Home & Kitchen'), ('Sports & Outdoors'), ('Clothing')) as v(name)
where not exists (select 1 from categories c where c.name = v.name);

insert into products (name, description, price, stock, image_url, category_id, created_at, updated_at)
select v.name, v.description, v.price, v.stock, v.image_url, c.id, now(), now()
from (values
    ('Wireless Headphones', 'Over-ear Bluetooth headphones with active noise cancelling and 30-hour battery.', 129.99, 40, 'https://picsum.photos/seed/headphones/600/400', 'Electronics'),
    ('Mechanical Keyboard', 'Tenkeyless keyboard with hot-swappable switches and white backlight.', 89.50, 25, 'https://picsum.photos/seed/keyboard/600/400', 'Electronics'),
    ('4K Monitor 27"', '27-inch IPS monitor, 3840x2160, USB-C with 65 W power delivery.', 349.00, 12, 'https://picsum.photos/seed/monitor/600/400', 'Electronics'),
    ('USB-C Charger 65W', 'Compact GaN charger with two USB-C ports and one USB-A port.', 39.90, 100, 'https://picsum.photos/seed/charger/600/400', 'Electronics'),
    ('Smartwatch', 'Fitness tracking, heart-rate monitor and 7-day battery life.', 199.00, 3, 'https://picsum.photos/seed/smartwatch/600/400', 'Electronics'),
    ('Clean Architecture', 'A craftsman''s guide to software structure and design.', 32.99, 30, 'https://picsum.photos/seed/clean-architecture/600/400', 'Books'),
    ('Designing Data-Intensive Applications', 'The big ideas behind reliable, scalable and maintainable systems.', 45.00, 18, 'https://picsum.photos/seed/data-intensive/600/400', 'Books'),
    ('Java Concurrency in Practice', 'Threads, locks and the Java memory model explained.', 41.50, 10, 'https://picsum.photos/seed/java-concurrency/600/400', 'Books'),
    ('Domain-Driven Design', 'Tackling complexity in the heart of software.', 54.20, 7, 'https://picsum.photos/seed/ddd/600/400', 'Books'),
    ('Chef''s Knife 8"', 'High-carbon stainless steel blade with a full-tang handle.', 59.00, 22, 'https://picsum.photos/seed/knife/600/400', 'Home & Kitchen'),
    ('French Press', '1-litre borosilicate glass coffee press with a steel filter.', 24.95, 35, 'https://picsum.photos/seed/french-press/600/400', 'Home & Kitchen'),
    ('Cast Iron Skillet', 'Pre-seasoned 12-inch skillet for stovetop and oven.', 34.00, 15, 'https://picsum.photos/seed/skillet/600/400', 'Home & Kitchen'),
    ('Electric Kettle', '1.7-litre kettle with temperature control and keep-warm mode.', 49.99, 0, 'https://picsum.photos/seed/kettle/600/400', 'Home & Kitchen'),
    ('Yoga Mat', '6 mm non-slip mat with a carrying strap.', 27.00, 50, 'https://picsum.photos/seed/yoga-mat/600/400', 'Sports & Outdoors'),
    ('Running Shoes', 'Lightweight road running shoes with a cushioned midsole.', 110.00, 20, 'https://picsum.photos/seed/running-shoes/600/400', 'Sports & Outdoors'),
    ('Camping Tent', 'Two-person waterproof tent, 2.1 kg.', 149.00, 6, 'https://picsum.photos/seed/tent/600/400', 'Sports & Outdoors'),
    ('Water Bottle', 'Insulated 750 ml stainless steel bottle.', 19.99, 80, 'https://picsum.photos/seed/bottle/600/400', 'Sports & Outdoors'),
    ('Rain Jacket', 'Packable waterproof jacket with sealed seams.', 79.00, 14, 'https://picsum.photos/seed/rain-jacket/600/400', 'Clothing'),
    ('Merino T-Shirt', 'Breathable merino wool t-shirt for everyday wear.', 45.00, 40, 'https://picsum.photos/seed/merino/600/400', 'Clothing'),
    ('Wool Socks (3 pack)', 'Cushioned hiking socks, merino blend.', 21.50, 60, 'https://picsum.photos/seed/socks/600/400', 'Clothing')
) as v(name, description, price, stock, image_url, category)
join categories c on c.name = v.category
where not exists (select 1 from products p where p.name = v.name);
