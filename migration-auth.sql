-- Đăng ký / đăng nhập / quên mật khẩu.
-- 1) Bảng password_reset_tokens.
-- 2) Unique index cho users.username (username = email khi tự đăng ký) để hai request đăng ký
--    cùng lúc không tạo trùng tài khoản. Script dừng ở bước 2 nếu DB đang có username trùng.
-- Chạy một lần trên shop_db. Chạy lại an toàn.
USE shop_db;

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id          VARCHAR(36)  NOT NULL PRIMARY KEY,
    user_id     VARCHAR(36)  NOT NULL,
    token_hash  VARCHAR(64)  NOT NULL,
    expires_at  DATETIME     NOT NULL,
    used_at     DATETIME     NULL,
    deleted     TINYINT(1)   NOT NULL DEFAULT 0,
    created_at  DATETIME     NULL,
    created_by  VARCHAR(36)  NULL,
    updated_at  DATETIME     NULL,
    updated_by  VARCHAR(36)  NULL,
    CONSTRAINT uk_password_reset_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_tokens_user FOREIGN KEY (user_id) REFERENCES users(id)
);

SET @has_index = (SELECT COUNT(*) FROM information_schema.STATISTICS
                  WHERE TABLE_SCHEMA = 'shop_db' AND TABLE_NAME = 'users'
                    AND COLUMN_NAME = 'username' AND NON_UNIQUE = 0);
SET @ddl = IF(@has_index = 0,
              'ALTER TABLE users ADD CONSTRAINT uk_users_username UNIQUE (username)',
              'SELECT ''users.username đã unique''');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
