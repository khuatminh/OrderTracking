-- Dữ liệu mẫu: Chi tiết & Theo dõi hành trình đơn hàng.
-- Chạy seed.sql trước: user_demo / User123! ; admin_demo / Admin123!
-- Chạy lại chỉ bổ sung bản ghi thiếu, không reset trạng thái hoặc mật khẩu.
-- SQL chạy trực tiếp không đi qua JPA Auditing; audit được ghi rõ để minh họa lịch sử.
USE shop_db;
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO categories (id, name, description, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000101', 'Thời trang - theo dõi đơn demo', 'Dữ liệu riêng cho màn hình chi tiết đơn hàng', TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM categories WHERE id = '70000000-0000-4000-8000-000000000101');

INSERT INTO products (id, name, description, category_id, product_thumb, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000201', 'Giày chạy bộ Pro Runner X1', 'Giày chạy bộ màu đỏ', '70000000-0000-4000-8000-000000000101', NULL, TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM products WHERE id = '70000000-0000-4000-8000-000000000201');

INSERT INTO products (id, name, description, category_id, product_thumb, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000202', 'Đồng hồ Classic Minimalist', 'Đồng hồ dây kim loại màu bạc', '70000000-0000-4000-8000-000000000101', NULL, TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM products WHERE id = '70000000-0000-4000-8000-000000000202');

INSERT INTO product_variants (id, product_id, name, sku, price, color, size, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000301', '70000000-0000-4000-8000-000000000201', 'Pro Runner X1 - Đỏ - 42', 'TRACK-DEMO-RUN-RED-42', 1290000, 'Đỏ', '42', TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM product_variants WHERE id = '70000000-0000-4000-8000-000000000301');

INSERT INTO product_variants (id, product_id, name, sku, price, color, size, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000302', '70000000-0000-4000-8000-000000000202', 'Classic Minimalist - Bạc', 'TRACK-DEMO-WATCH-SILVER', 990000, 'Bạc', 'Tiêu chuẩn', TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM product_variants WHERE id = '70000000-0000-4000-8000-000000000302');

INSERT INTO carriers (id, name, code, phone_number, is_active, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000401', 'Express Demo', 'TRACK_DEMO_EXPRESS', '19001234', 1, TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'system', TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), 'system', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM carriers WHERE id = '70000000-0000-4000-8000-000000000401');

INSERT INTO orders (id, user_id, subtotal_amount, discount_amount, shipping_fee, total_amount, status, recipient_name, recipient_phone, shipping_address, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000701', (SELECT id FROM users WHERE username = 'user_demo' AND deleted = 0 LIMIT 1), 3270000, 163500, 30000, 3136500, 'SHIPPING', 'Nguyễn Minh Demo', '0900000002', '123 Nguyễn Trãi, Thanh Xuân, Hà Nội', TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(HOUR, -1, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM orders WHERE id = '70000000-0000-4000-8000-000000000701');

INSERT INTO orders (id, user_id, subtotal_amount, discount_amount, shipping_fee, total_amount, status, recipient_name, recipient_phone, shipping_address, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000702', (SELECT id FROM users WHERE username = 'user_demo' AND deleted = 0 LIMIT 1), 1290000, 64500, 30000, 1255500, 'PENDING', 'Nguyễn Minh Demo', '0900000002', '123 Nguyễn Trãi, Thanh Xuân, Hà Nội', TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM orders WHERE id = '70000000-0000-4000-8000-000000000702');

INSERT INTO orders (id, user_id, subtotal_amount, discount_amount, shipping_fee, total_amount, status, recipient_name, recipient_phone, shipping_address, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000703', (SELECT id FROM users WHERE username = 'user_demo' AND deleted = 0 LIMIT 1), 990000, 49500, 30000, 970500, 'DELIVERED', 'Nguyễn Minh Demo', '0900000002', '123 Nguyễn Trãi, Thanh Xuân, Hà Nội', TIMESTAMPADD(DAY, -5, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM orders WHERE id = '70000000-0000-4000-8000-000000000703');

INSERT INTO orders (id, user_id, subtotal_amount, discount_amount, shipping_fee, total_amount, status, recipient_name, recipient_phone, shipping_address, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000704', (SELECT id FROM users WHERE username = 'user_demo' AND deleted = 0 LIMIT 1), 1290000, 64500, 30000, 1255500, 'CANCELLED', 'Nguyễn Minh Demo', '0900000002', '123 Nguyễn Trãi, Thanh Xuân, Hà Nội', TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM orders WHERE id = '70000000-0000-4000-8000-000000000704');

INSERT INTO order_items (id, order_id, product_variant_id, quantity, unit_price, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000801', '70000000-0000-4000-8000-000000000701', '70000000-0000-4000-8000-000000000301', 1, 1290000, TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM order_items WHERE id = '70000000-0000-4000-8000-000000000801');

INSERT INTO order_items (id, order_id, product_variant_id, quantity, unit_price, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000802', '70000000-0000-4000-8000-000000000701', '70000000-0000-4000-8000-000000000302', 2, 990000, TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM order_items WHERE id = '70000000-0000-4000-8000-000000000802');

INSERT INTO order_items (id, order_id, product_variant_id, quantity, unit_price, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000803', '70000000-0000-4000-8000-000000000702', '70000000-0000-4000-8000-000000000301', 1, 1290000, TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM order_items WHERE id = '70000000-0000-4000-8000-000000000803');

INSERT INTO order_items (id, order_id, product_variant_id, quantity, unit_price, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000804', '70000000-0000-4000-8000-000000000703', '70000000-0000-4000-8000-000000000302', 1, 990000, TIMESTAMPADD(DAY, -5, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -5, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM order_items WHERE id = '70000000-0000-4000-8000-000000000804');

INSERT INTO order_items (id, order_id, product_variant_id, quantity, unit_price, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000805', '70000000-0000-4000-8000-000000000704', '70000000-0000-4000-8000-000000000301', 1, 1290000, TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM order_items WHERE id = '70000000-0000-4000-8000-000000000805');

INSERT INTO payments (id, order_id, payment_method, amount, status, transaction_id, paid_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000901', '70000000-0000-4000-8000-000000000701', 'BANK_TRANSFER', 3136500, 'PAID', 'TRACK-DEMO-PAY-901', TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM payments WHERE id = '70000000-0000-4000-8000-000000000901');

INSERT INTO payments (id, order_id, payment_method, amount, status, transaction_id, paid_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000902', '70000000-0000-4000-8000-000000000703', 'BANK_TRANSFER', 970500, 'PAID', 'TRACK-DEMO-PAY-902', TIMESTAMPADD(DAY, -5, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -5, CURRENT_TIMESTAMP), 'user_demo', TIMESTAMPADD(DAY, -5, CURRENT_TIMESTAMP), 'user_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM payments WHERE id = '70000000-0000-4000-8000-000000000902');

INSERT INTO shipments (id, order_id, carrier_id, status, tracking_number, shipped_at, delivered_at, estimated_delivery_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000501', '70000000-0000-4000-8000-000000000701', '70000000-0000-4000-8000-000000000401', 'AT_SORT_FACILITY', 'TRACK-DEMO-0001', TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP), NULL, TIMESTAMPADD(DAY, 2, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP), 'system', TIMESTAMPADD(HOUR, -1, CURRENT_TIMESTAMP), 'system', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM shipments WHERE id = '70000000-0000-4000-8000-000000000501');

INSERT INTO shipments (id, order_id, carrier_id, status, tracking_number, shipped_at, delivered_at, estimated_delivery_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000502', '70000000-0000-4000-8000-000000000703', '70000000-0000-4000-8000-000000000401', 'DELIVERED', 'TRACK-DEMO-0002', TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), 'system', TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), 'system', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM shipments WHERE id = '70000000-0000-4000-8000-000000000502');

INSERT INTO shipments (id, order_id, carrier_id, status, tracking_number, shipped_at, delivered_at, estimated_delivery_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000503', '70000000-0000-4000-8000-000000000704', '70000000-0000-4000-8000-000000000401', 'FAILED', 'TRACK-DEMO-0003', TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), NULL, TIMESTAMPADD(DAY, 1, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'system', TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), 'system', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM shipments WHERE id = '70000000-0000-4000-8000-000000000503');

INSERT INTO tracking_logs (id, shipment_id, status, location, note, occurred_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000601', '70000000-0000-4000-8000-000000000501', 'PICKED_UP', 'Kho tổng TP. Hồ Chí Minh', 'Đã nhận hàng từ kho và bàn giao cho hãng vận chuyển', TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP), 'warehouse_demo', TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP), 'warehouse_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM tracking_logs WHERE id = '70000000-0000-4000-8000-000000000601');

INSERT INTO tracking_logs (id, shipment_id, status, location, note, occurred_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000602', '70000000-0000-4000-8000-000000000501', 'IN_TRANSIT', 'Trung tâm trung chuyển Đà Nẵng', 'Kiện hàng đang được vận chuyển ra Hà Nội', TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), 'shipper_demo', TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), 'shipper_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM tracking_logs WHERE id = '70000000-0000-4000-8000-000000000602');

INSERT INTO tracking_logs (id, shipment_id, status, location, note, occurred_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000603', '70000000-0000-4000-8000-000000000501', 'AT_SORT_FACILITY', 'Trung tâm phân loại Hà Nội', 'Đã quét mã kiện hàng, chuẩn bị giao chặng cuối', TIMESTAMPADD(HOUR, -1, CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR, -1, CURRENT_TIMESTAMP), 'system', TIMESTAMPADD(HOUR, -1, CURRENT_TIMESTAMP), 'system', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM tracking_logs WHERE id = '70000000-0000-4000-8000-000000000603');

INSERT INTO tracking_logs (id, shipment_id, status, location, note, occurred_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000604', '70000000-0000-4000-8000-000000000502', 'PICKED_UP', 'Kho tổng Hà Nội', 'Đã nhận hàng từ kho', TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), 'warehouse_demo', TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), 'warehouse_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM tracking_logs WHERE id = '70000000-0000-4000-8000-000000000604');

INSERT INTO tracking_logs (id, shipment_id, status, location, note, occurred_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000605', '70000000-0000-4000-8000-000000000502', 'DELIVERED', '123 Nguyễn Trãi, Thanh Xuân, Hà Nội', 'Đã giao cho Nguyễn Minh Demo', TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), 'shipper_demo', TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), 'shipper_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM tracking_logs WHERE id = '70000000-0000-4000-8000-000000000605');

INSERT INTO tracking_logs (id, shipment_id, status, location, note, occurred_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000606', '70000000-0000-4000-8000-000000000503', 'PICKED_UP', 'Kho tổng Hà Nội', 'Đã nhận hàng từ kho', TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'warehouse_demo', TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), 'warehouse_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM tracking_logs WHERE id = '70000000-0000-4000-8000-000000000606');

INSERT INTO tracking_logs (id, shipment_id, status, location, note, occurred_at, created_at, created_by, updated_at, updated_by, deleted)
SELECT '70000000-0000-4000-8000-000000000607', '70000000-0000-4000-8000-000000000503', 'FAILED', 'Bưu cục Thanh Xuân, Hà Nội', 'Không liên hệ được người nhận', TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), 'shipper_demo', TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), 'shipper_demo', 0 FROM DUAL
WHERE EXISTS (SELECT 1 FROM users WHERE username = 'user_demo' AND deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM tracking_logs WHERE id = '70000000-0000-4000-8000-000000000607');

COMMIT;

-- Kết quả: phải có 4 đơn nếu tài khoản user_demo tồn tại và đang hoạt động.
SELECT o.id, o.status, o.total_amount, u.username FROM orders o JOIN users u ON u.id = o.user_id
WHERE o.id IN ('70000000-0000-4000-8000-000000000701', '70000000-0000-4000-8000-000000000702', '70000000-0000-4000-8000-000000000703', '70000000-0000-4000-8000-000000000704') ORDER BY o.id;
