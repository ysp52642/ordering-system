-- ============================================================
-- V3__rbac_permissions.sql - RBAC 角色、細粒度權限與後台帳號擴充
-- ============================================================

-- 1. 角色資料表
CREATE TABLE roles (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(40)  NOT NULL UNIQUE,
    name        VARCHAR(80)  NOT NULL,
    description VARCHAR(255),
    is_system   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- 2. 細粒度權限項目資料表
CREATE TABLE permissions (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(50)  NOT NULL UNIQUE,
    name        VARCHAR(80)  NOT NULL,
    module      VARCHAR(40)  NOT NULL,
    description VARCHAR(255),
    sort_order  INT          NOT NULL DEFAULT 0
);

-- 3. 角色與權限多對多關聯表
CREATE TABLE role_permissions (
    role_id       BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_id BIGINT NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE INDEX idx_role_permissions_role_id ON role_permissions(role_id);

-- 4. 預設 4 組角色
INSERT INTO roles (code, name, description, is_system) VALUES
    ('ADMIN',   '超級管理員', '擁有系統所有功能與權限管理最高權限', TRUE),
    ('MANAGER', '門市店長',   '管理廚房出餐、菜單規格、餐桌與員工帳號', FALSE),
    ('KITCHEN', '廚房人員',   '專責檢視廚房看板並操作出餐狀態', FALSE),
    ('STAFF',   '外場人員',   '檢視出餐進度與菜單，並管理餐桌狀態', FALSE);

-- 5. 預設 8 項細粒度權限（依功能模組 + 讀寫切分）
INSERT INTO permissions (code, name, module, description, sort_order) VALUES
    ('KITCHEN_VIEW',   '檢視廚房看板',   'KITCHEN',  '瀏覽即時進單、製作中與可出餐訂單清單', 1),
    ('KITCHEN_MANAGE', '操作出餐狀態',   'KITCHEN',  '推進訂單狀態（製作中／可出餐／結案）或取消訂單', 2),
    ('MENU_VIEW',      '檢視後台菜單',   'MENU',     '檢視餐點清單、分類與 JSONB 規格設定', 3),
    ('MENU_MANAGE',    '編輯菜單與規格', 'MENU',     '新增、修改、刪除餐點、調整動態規格與切換上下架', 4),
    ('TABLE_VIEW',     '檢視餐桌清單',   'TABLE',    '檢視餐桌狀態與各桌 QR 點餐連結', 5),
    ('TABLE_MANAGE',   '管理餐桌設定',   'TABLE',    '新增、編輯、刪除餐桌與調整狀態', 6),
    ('USER_MANAGE',    '管理員工帳號',   'SECURITY', '新增、編輯、停用後台員工帳號與指派角色', 7),
    ('ROLE_MANAGE',    '管理角色與權限', 'SECURITY', '新增與編輯角色，以及勾選角色權限矩陣', 8);

-- 6. 預設角色權限配置
-- ADMIN：全部 8 項權限
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r CROSS JOIN permissions p
WHERE r.code = 'ADMIN';

-- MANAGER：除 ROLE_MANAGE 外之其餘 7 項
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r JOIN permissions p ON p.code IN (
    'KITCHEN_VIEW', 'KITCHEN_MANAGE',
    'MENU_VIEW', 'MENU_MANAGE',
    'TABLE_VIEW', 'TABLE_MANAGE',
    'USER_MANAGE'
)
WHERE r.code = 'MANAGER';

-- KITCHEN：廚房檢視與出餐操作
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r JOIN permissions p ON p.code IN ('KITCHEN_VIEW', 'KITCHEN_MANAGE')
WHERE r.code = 'KITCHEN';

-- STAFF：檢視廚房／菜單／餐桌 + 管理餐桌
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r JOIN permissions p ON p.code IN ('KITCHEN_VIEW', 'MENU_VIEW', 'TABLE_VIEW', 'TABLE_MANAGE')
WHERE r.code = 'STAFF';

-- 7. 擴充 admin_users 支援啟用狀態、更新時間與角色外鍵
ALTER TABLE admin_users
    ADD COLUMN active     BOOLEAN     NOT NULL DEFAULT TRUE,
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();

ALTER TABLE admin_users
    ADD CONSTRAINT fk_admin_users_role
    FOREIGN KEY (role) REFERENCES roles(code) ON UPDATE CASCADE;

-- 8. 補入兩組範例角色帳號（密碼皆為 admin123，方便立即測試不同權限）
INSERT INTO admin_users (username, password_hash, display_name, role, active) VALUES
    ('manager', '$2a$10$kOC1qER4aA1s/7.zZHAR1Of0X/aKnid3XzTnZZX6HasMg/xEEGyk6', '林店長', 'MANAGER', TRUE),
    ('chef',    '$2a$10$kOC1qER4aA1s/7.zZHAR1Of0X/aKnid3XzTnZZX6HasMg/xEEGyk6', '陳主廚', 'KITCHEN', TRUE);
