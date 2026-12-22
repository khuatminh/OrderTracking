-- Optimistic locking cho form sửa sản phẩm (entity Product có @Version).
-- Mỗi lần sản phẩm được lưu, version tăng 1. Lưu với version cũ sẽ bị từ chối (409).
-- Chạy một lần trên shop_db. Chạy lại an toàn: chỉ thêm cột khi chưa có.
USE shop_db;

SET @has_version = (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = 'shop_db' AND TABLE_NAME = 'products' AND COLUMN_NAME = 'version');
SET @ddl = IF(@has_version = 0,
              'ALTER TABLE products ADD COLUMN version BIGINT NOT NULL DEFAULT 0',
              'SELECT ''products.version đã tồn tại''');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
