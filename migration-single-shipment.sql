-- Mỗi đơn chỉ có một lần giao: thêm UNIQUE trên shipments.order_id.
-- Chạy một lần trên shop_db sau migration-shipper.sql. Chạy lại an toàn: chỉ thêm khi chưa có.
--
-- Nếu DB đang có đơn nhiều shipment (dữ liệu cũ theo luồng "giao lại"), script KHÔNG tự xóa gì:
-- nó in danh sách các đơn đó và bỏ qua bước thêm UNIQUE. Hãy xử lý tay (hoặc nạp lại seed-full.sql
-- trên DB mới) rồi chạy lại.
USE shop_db;
SET NAMES utf8mb4;

SELECT order_id, COUNT(*) AS shipment_count
FROM shipments
GROUP BY order_id
HAVING COUNT(*) > 1;

SET @duplicates = (SELECT COUNT(*) FROM (
                       SELECT order_id FROM shipments GROUP BY order_id HAVING COUNT(*) > 1) d);
SET @has_index = (SELECT COUNT(*) FROM information_schema.STATISTICS
                  WHERE TABLE_SCHEMA = 'shop_db' AND TABLE_NAME = 'shipments'
                    AND INDEX_NAME = 'uk_shipments_order_id');
SET @ddl = IF(@has_index > 0,
              'SELECT ''uk_shipments_order_id đã tồn tại''',
              IF(@duplicates > 0,
                 'SELECT ''Còn đơn có nhiều shipment (xem danh sách ở trên), chưa thêm UNIQUE''',
                 'ALTER TABLE shipments ADD CONSTRAINT uk_shipments_order_id UNIQUE (order_id)'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
