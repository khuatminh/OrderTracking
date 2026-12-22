-- Dữ liệu thử cho màn hình Giỏ hàng & Kiểm tra tồn kho.
-- Chạy seed.sql trước để có tài khoản user_demo.
-- Giá tiền là số nguyên VND. Chỉ cập nhật tên và mô tả của dữ liệu demo; không đặt lại tồn kho hay giỏ hàng.
USE shop_db;
SET NAMES utf8mb4;
START TRANSACTION;
SET @demo_user = (SELECT id FROM users WHERE username = 'user_demo' AND deleted = 0 LIMIT 1);

INSERT INTO categories (id, name, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000101', 'Thiết bị công nghiệp demo', NOW(), @demo_user, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE id = '00000000-0000-4000-8000-000000000101');

INSERT INTO products (id, name, category_id, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000201', 'Vòng bi thép loại A', '00000000-0000-4000-8000-000000000101', NOW(), @demo_user, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = '00000000-0000-4000-8000-000000000201');

INSERT INTO product_variants (id, product_id, name, sku, price, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000301', '00000000-0000-4000-8000-000000000201', 'Vòng bi thép loại A', 'IND-7729-PX', 1240500, NOW(), @demo_user, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000301' OR sku = 'IND-7729-PX');

INSERT INTO inventory (id, product_variant_id, quantity_in_stock, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000401', '00000000-0000-4000-8000-000000000301', 20, NOW(), @demo_user, 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000301')
  AND NOT EXISTS (SELECT 1 FROM inventory WHERE id = '00000000-0000-4000-8000-000000000401');

INSERT INTO products (id, name, category_id, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000202', 'Bộ điều khiển vận chuyển V4', '00000000-0000-4000-8000-000000000101', NOW(), @demo_user, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = '00000000-0000-4000-8000-000000000202');

INSERT INTO product_variants (id, product_id, name, sku, price, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000302', '00000000-0000-4000-8000-000000000202', 'Bộ điều khiển vận chuyển V4', 'HUB-990-MOD', 4850000, NOW(), @demo_user, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000302' OR sku = 'HUB-990-MOD');

INSERT INTO inventory (id, product_variant_id, quantity_in_stock, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000402', '00000000-0000-4000-8000-000000000302', 2, NOW(), @demo_user, 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000302')
  AND NOT EXISTS (SELECT 1 FROM inventory WHERE id = '00000000-0000-4000-8000-000000000402');

INSERT INTO products (id, name, category_id, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000203', 'Dây cáp chịu lực', '00000000-0000-4000-8000-000000000101', NOW(), @demo_user, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = '00000000-0000-4000-8000-000000000203');

INSERT INTO product_variants (id, product_id, name, sku, price, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000303', '00000000-0000-4000-8000-000000000203', 'Dây cáp chịu lực', 'CAB-441-EXT', 215750, NOW(), @demo_user, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000303' OR sku = 'CAB-441-EXT');

INSERT INTO inventory (id, product_variant_id, quantity_in_stock, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000403', '00000000-0000-4000-8000-000000000303', 0, NOW(), @demo_user, 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000303')
  AND NOT EXISTS (SELECT 1 FROM inventory WHERE id = '00000000-0000-4000-8000-000000000403');

INSERT INTO carts (id, user_id, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000501', @demo_user, NOW(), @demo_user, 0 FROM DUAL
WHERE @demo_user IS NOT NULL AND NOT EXISTS (SELECT 1 FROM carts WHERE id = '00000000-0000-4000-8000-000000000501');

INSERT INTO cart_items (id, cart_id, product_variant_id, quantity, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000601', c.id, '00000000-0000-4000-8000-000000000301', 12, NOW(), @demo_user, 0
FROM carts c WHERE c.id = '00000000-0000-4000-8000-000000000501' AND c.user_id = @demo_user
  AND EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000301')
  AND NOT EXISTS (SELECT 1 FROM cart_items WHERE id = '00000000-0000-4000-8000-000000000601');

INSERT INTO cart_items (id, cart_id, product_variant_id, quantity, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000602', c.id, '00000000-0000-4000-8000-000000000302', 1, NOW(), @demo_user, 0
FROM carts c WHERE c.id = '00000000-0000-4000-8000-000000000501' AND c.user_id = @demo_user
  AND EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000302')
  AND NOT EXISTS (SELECT 1 FROM cart_items WHERE id = '00000000-0000-4000-8000-000000000602');

INSERT INTO cart_items (id, cart_id, product_variant_id, quantity, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000603', c.id, '00000000-0000-4000-8000-000000000303', 5, NOW(), @demo_user, 0
FROM carts c WHERE c.id = '00000000-0000-4000-8000-000000000501' AND c.user_id = @demo_user
  AND EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000303')
  AND NOT EXISTS (SELECT 1 FROM cart_items WHERE id = '00000000-0000-4000-8000-000000000603');

-- Bổ sung thông tin tiếng Việt cho các sản phẩm demo đã seed trước đó.
UPDATE products SET name = 'Vòng bi thép', description = 'Vòng bi thép dùng cho máy móc công nghiệp.'
WHERE id = '00000000-0000-4000-8000-000000000201';
UPDATE products SET name = 'Bộ điều khiển vận chuyển', description = 'Bộ điều khiển hỗ trợ theo dõi và điều phối vận chuyển.'
WHERE id = '00000000-0000-4000-8000-000000000202';
UPDATE products SET name = 'Dây cáp chịu lực', description = 'Dây cáp bền chắc dùng để buộc và cố định hàng hóa.'
WHERE id = '00000000-0000-4000-8000-000000000203';

UPDATE product_variants SET name = 'Vòng bi thép loại A', color = 'Bạc', size = '20 mm'
WHERE id = '00000000-0000-4000-8000-000000000301';
UPDATE product_variants SET name = 'Bộ điều khiển phiên bản V4', color = 'Đen', size = 'Tiêu chuẩn'
WHERE id = '00000000-0000-4000-8000-000000000302';
UPDATE product_variants SET name = 'Dây cáp dài 5 mét', color = 'Đen', size = '5 m'
WHERE id = '00000000-0000-4000-8000-000000000303';

-- Thêm hai biến thể để một sản phẩm có nhiều lựa chọn.
INSERT INTO product_variants (id, product_id, name, sku, price, color, size, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000304', '00000000-0000-4000-8000-000000000201',
       'Vòng bi thép loại B', 'VONG-BI-B-30', 1450000, 'Bạc', '30 mm', NOW(), @demo_user, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000304' OR sku = 'VONG-BI-B-30');

INSERT INTO product_variants (id, product_id, name, sku, price, color, size, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000305', '00000000-0000-4000-8000-000000000203',
       'Dây cáp dài 10 mét', 'DAY-CAP-10M', 390000, 'Xám', '10 m', NOW(), @demo_user, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000305' OR sku = 'DAY-CAP-10M');

INSERT INTO inventory (id, product_variant_id, quantity_in_stock, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000404', '00000000-0000-4000-8000-000000000304', 15, NOW(), @demo_user, 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000304')
  AND NOT EXISTS (SELECT 1 FROM inventory WHERE id = '00000000-0000-4000-8000-000000000404');

INSERT INTO inventory (id, product_variant_id, quantity_in_stock, created_at, created_by, deleted)
SELECT '00000000-0000-4000-8000-000000000405', '00000000-0000-4000-8000-000000000305', 10, NOW(), @demo_user, 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM product_variants WHERE id = '00000000-0000-4000-8000-000000000305')
  AND NOT EXISTS (SELECT 1 FROM inventory WHERE id = '00000000-0000-4000-8000-000000000405');

COMMIT;
