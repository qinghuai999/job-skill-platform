CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Unique user identifier; carried as the JWT subject',
    email         VARCHAR(255) NOT NULL COMMENT 'Login identifier, stored lower-case',
    password_hash VARCHAR(255) NOT NULL COMMENT 'BCrypt hash of the password; the plain-text password is never stored',
    display_name  VARCHAR(100) NOT NULL COMMENT 'Name shown in the user interface',
    role          TINYINT      NOT NULL DEFAULT 0 COMMENT 'User role: 0=USER, 1=ADMIN',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'When the account was registered (UTC)',
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'When the account was last modified (UTC)',
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email)
) COMMENT = 'Registered accounts. Owned by user-service; no other service reads this table';
