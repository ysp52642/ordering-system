-- ============================================================
-- V1__init.sql - 餐飲點餐系統初始資料表結構
-- ============================================================

-- 1. 管理員帳號資料表
CREATE TABLE admin_users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    display_name  VARCHAR(100) NOT NULL,
    role          VARCHAR(30)  NOT NULL DEFAULT 'ADMIN',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- 2. 餐桌資料表
CREATE TABLE dining_tables (
    id          BIGSERIAL PRIMARY KEY,
    table_code  VARCHAR(30)  NOT NULL UNIQUE,
    table_name  VARCHAR(100) NOT NULL,
    capacity    INT          NOT NULL DEFAULT 4 CHECK (capacity > 0),
    status      VARCHAR(20)  NOT NULL DEFAULT 'AVAILABLE'
                CHECK (status IN ('AVAILABLE', 'OCCUPIED', 'INACTIVE')),
    qr_token    VARCHAR(64)  NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- 3. 餐點分類資料表
CREATE TABLE menu_categories (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    sort_order  INT          NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- 4. 餐點品項資料表（options_schema 使用 JSONB 儲存動態規格）
CREATE TABLE menu_items (
    id             BIGSERIAL PRIMARY KEY,
    category_id    BIGINT         NOT NULL REFERENCES menu_categories(id),
    name           VARCHAR(120)   NOT NULL,
    description    TEXT,
    base_price     NUMERIC(10, 2) NOT NULL CHECK (base_price >= 0),
    image_url      VARCHAR(500),
    options_schema JSONB          NOT NULL DEFAULT '[]'::jsonb,
    is_available   BOOLEAN        NOT NULL DEFAULT TRUE,
    sort_order     INT            NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_menu_items_category_id ON menu_items(category_id);
CREATE INDEX idx_menu_items_available ON menu_items(is_available);

-- 5. 訂單主表
CREATE TABLE orders (
    id           BIGSERIAL PRIMARY KEY,
    order_no     VARCHAR(32)    NOT NULL UNIQUE,
    table_id     BIGINT         NOT NULL REFERENCES dining_tables(id),
    table_code   VARCHAR(30)    NOT NULL,
    status       VARCHAR(20)    NOT NULL DEFAULT 'PENDING'
                 CHECK (status IN ('PENDING', 'PREPARING', 'READY', 'COMPLETED', 'CANCELLED')),
    total_amount NUMERIC(10, 2) NOT NULL CHECK (total_amount >= 0),
    note         TEXT,
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_orders_status ON orders(status);
CREATE INDEX idx_orders_created_at ON orders(created_at DESC);
CREATE INDEX idx_orders_table_id ON orders(table_id);

-- 6. 訂單明細表（selected_options 使用 JSONB 儲存顧客所選規格快照）
CREATE TABLE order_items (
    id               BIGSERIAL PRIMARY KEY,
    order_id         BIGINT         NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    menu_item_id     BIGINT         NOT NULL REFERENCES menu_items(id),
    item_name        VARCHAR(120)   NOT NULL,
    base_price       NUMERIC(10, 2) NOT NULL CHECK (base_price >= 0),
    unit_price       NUMERIC(10, 2) NOT NULL CHECK (unit_price >= 0),
    quantity         INT            NOT NULL CHECK (quantity > 0),
    subtotal         NUMERIC(10, 2) NOT NULL CHECK (subtotal >= 0),
    selected_options JSONB          NOT NULL DEFAULT '[]'::jsonb,
    item_note        VARCHAR(255)
);

CREATE INDEX idx_order_items_order_id ON order_items(order_id);
