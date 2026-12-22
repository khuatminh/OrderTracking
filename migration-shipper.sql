-- API shipper: gán shipment cho shipper, lưu ảnh đồng kiểm + chữ ký, thêm role SHIPPER và tài khoản demo.
-- shipper_demo / Shipper123!
-- Chạy một lần trên shop_db sau seed.sql. Chạy lại an toàn: chỉ thêm cột/bản ghi khi chưa có.
USE shop_db;
SET NAMES utf8mb4;

-- shipments.shipper_id
SET @has_col = (SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = 'shop_db' AND TABLE_NAME = 'shipments' AND COLUMN_NAME = 'shipper_id');
SET @ddl = IF(@has_col = 0,
              'ALTER TABLE shipments ADD COLUMN shipper_id VARCHAR(36) NULL, ADD CONSTRAINT fk_shipments_shipper FOREIGN KEY (shipper_id) REFERENCES users(id)',
              'SELECT ''shipments.shipper_id đã tồn tại''');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- shipments.proof_photo_url
SET @has_col = (SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = 'shop_db' AND TABLE_NAME = 'shipments' AND COLUMN_NAME = 'proof_photo_url');
SET @ddl = IF(@has_col = 0,
              'ALTER TABLE shipments ADD COLUMN proof_photo_url VARCHAR(500) NULL',
              'SELECT ''shipments.proof_photo_url đã tồn tại''');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- shipments.signature_url
SET @has_col = (SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = 'shop_db' AND TABLE_NAME = 'shipments' AND COLUMN_NAME = 'signature_url');
SET @ddl = IF(@has_col = 0,
              'ALTER TABLE shipments ADD COLUMN signature_url VARCHAR(500) NULL',
              'SELECT ''shipments.signature_url đã tồn tại''');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

START TRANSACTION;

INSERT INTO roles (id, name, created_at, deleted)
SELECT UUID(), 'SHIPPER', NOW(), 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'SHIPPER');

INSERT INTO users
    (id, username, password_hash, name, email, phone, dob, created_at, deleted)
SELECT UUID(), 'shipper_demo', '$2a$10$mrOXbeT71FysX4n0xXuN7us/gogzp3SDDWGkjD5/tv3XCIK56vCtC',
       'Shipper demo', 'shipper.demo@example.com', '0900000003', '2000-01-01', NOW(), 0
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM users
    WHERE username = 'shipper_demo' OR email = 'shipper.demo@example.com'
);

INSERT INTO user_roles (id, user_id, role_id, created_at, created_by, deleted)
SELECT UUID(), u.id, r.id, NOW(), u.id, 0
FROM users u JOIN roles r ON r.name = 'SHIPPER' AND r.deleted = 0
WHERE u.username = 'shipper_demo' AND u.email = 'shipper.demo@example.com' AND u.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id
  );

COMMIT;
