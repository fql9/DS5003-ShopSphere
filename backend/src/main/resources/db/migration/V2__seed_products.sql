INSERT INTO products
(id, name, description, category, price, mrp, quantity, image_url)
VALUES
(1, 'AeroBeat Wireless Earbuds', 'True wireless earbuds with active noise cancellation and 30-hour battery.', 'Electronics', 2999.00, 4499.00, 48, 'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?w=600&q=80'),
(2, 'Stratus Smartwatch Pro', 'AMOLED smartwatch with heart-rate tracking and a 7-day battery.', 'Electronics', 6499.00, 8999.00, 23, 'https://images.unsplash.com/photo-1551816230-ef5deaed4a26?w=600&q=80'),
(3, 'Nimbus Running Shoes', 'Lightweight breathable running shoes with responsive cushioning.', 'Fashion', 3199.00, 3999.00, 65, 'https://images.unsplash.com/photo-1542291026-7eec264c27ff?w=600&q=80'),
(4, 'Lumen Desk Lamp', 'Touch-control LED desk lamp with adjustable brightness.', 'Home', 1499.00, 1999.00, 80, 'https://images.unsplash.com/photo-1507473885765-e6ed057f782c?w=600&q=80'),
(5, 'Caskette Leather Backpack', 'Vegan-leather backpack with padded laptop compartment.', 'Fashion', 2599.00, 3499.00, 34, 'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?w=600&q=80'),
(6, 'Pulse Bluetooth Speaker', 'Portable speaker with 12-hour playback.', 'Electronics', 1899.00, 2599.00, 56, 'https://images.unsplash.com/photo-1608043152269-423dbba4e7e1?w=600&q=80'),
(7, 'Aroma Ceramic Mug Set', 'Set of two hand-glazed ceramic mugs.', 'Home', 899.00, 1199.00, 120, 'https://images.unsplash.com/photo-1514228742587-6b1558fcca3d?w=600&q=80'),
(8, 'Zenith Polarized Sunglasses', 'UV400 polarized sunglasses with lightweight frame.', 'Fashion', 1299.00, 1799.00, 42, 'https://images.unsplash.com/photo-1572635196237-14b3f281503f?w=600&q=80'),
(9, 'Orbit Gaming Mouse', 'RGB gaming mouse with programmable buttons.', 'Electronics', 1599.00, 2199.00, 70, 'https://images.unsplash.com/photo-1527814050087-3793815479db?w=600&q=80'),
(10, 'Cocoon Memory Foam Pillow', 'Ergonomic support pillow with breathable cover.', 'Home', 1099.00, 1499.00, 90, 'https://images.unsplash.com/photo-1584100936595-c0654b55a2e2?w=600&q=80'),
(11, 'Voyage Travel Trolley', 'Hardshell trolley bag with spinner wheels.', 'Fashion', 4299.00, 5999.00, 18, 'https://images.unsplash.com/photo-1565026057447-bc90a3dceb87?w=600&q=80'),
(12, 'Flux Mechanical Keyboard', 'Mechanical keyboard with RGB backlight.', 'Electronics', 3499.00, 4299.00, 39, 'https://images.unsplash.com/photo-1587829741301-dc798b83add3?w=600&q=80');

INSERT INTO inventory_transactions
(product_id, type, quantity, previous_quantity, new_quantity, reason)
SELECT id, 'OPENING_BALANCE', quantity, 0, quantity, 'Initial catalogue seed'
FROM products
WHERE quantity > 0;
