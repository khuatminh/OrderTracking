-- Dữ liệu demo tối thiểu cho HTTP Basic: 2 role, 2 user, 2 liên kết.
-- admin_demo / Admin123! ; user_demo / User123!
-- Chạy lại không đổi mật khẩu hoặc ghi đè bản ghi đã có.
USE shop_db;
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO roles (id, name, created_at, deleted)
SELECT UUID(), 'ADMIN', NOW(), 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'ADMIN');

INSERT INTO roles (id, name, created_at, deleted)
SELECT UUID(), 'USER', NOW(), 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'USER');

INSERT INTO users
    (id, username, password_hash, name, email, phone, dob, created_at, deleted)
SELECT UUID(), 'admin_demo', '$2a$10$6SaJURcr3GzSWEciBGkmwePBqKjDu4jayBdittPIq16zOO6yo.eVi',
       'Quản trị viên demo', 'admin.demo@example.com', '0900000001', '2000-01-01', NOW(), 0
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM users
    WHERE username = 'admin_demo' OR email = 'admin.demo@example.com'
);

INSERT INTO users
    (id, username, password_hash, name, email, phone, dob, created_at, deleted)
SELECT UUID(), 'user_demo', '$2a$10$O4KcxV7Vp8IVwzxxHsqYMusKEBmP0VhGS8YwpRZo7i22J1zSnhCk.',
       'Người dùng demo', 'user.demo@example.com', '0900000002', '2000-01-01', NOW(), 0
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM users
    WHERE username = 'user_demo' OR email = 'user.demo@example.com'
);

INSERT INTO user_roles (id, user_id, role_id, created_at, created_by, deleted)
SELECT UUID(), u.id, r.id, NOW(), u.id, 0
FROM users u JOIN roles r ON r.name = 'ADMIN' AND r.deleted = 0
WHERE u.username = 'admin_demo' AND u.email = 'admin.demo@example.com' AND u.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id
  );

INSERT INTO user_roles (id, user_id, role_id, created_at, created_by, deleted)
SELECT UUID(), u.id, r.id, NOW(), u.id, 0
FROM users u JOIN roles r ON r.name = 'USER' AND r.deleted = 0
WHERE u.username = 'user_demo' AND u.email = 'user.demo@example.com' AND u.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id
  );

COMMIT;
