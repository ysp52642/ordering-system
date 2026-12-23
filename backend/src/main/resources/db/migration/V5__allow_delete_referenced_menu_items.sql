-- ============================================================
-- V5__allow_delete_referenced_menu_items.sql
-- 允許刪除已被歷史訂單引用的餐點（order_items 已保留品名與價格快照，將外鍵改為 ON DELETE SET NULL）
-- 並清除先前殘留的舊測試分類與餐點
-- ============================================================

ALTER TABLE order_items
    ALTER COLUMN menu_item_id DROP NOT NULL;

ALTER TABLE order_items
    DROP CONSTRAINT IF EXISTS order_items_menu_item_id_fkey;

ALTER TABLE order_items
    ADD CONSTRAINT order_items_menu_item_id_fkey
    FOREIGN KEY (menu_item_id) REFERENCES menu_items(id) ON DELETE SET NULL;

-- 清除已停用的舊測試餐點與舊分類（如殘留的「炙燒熟成牛排飯」與「招牌主餐」）
DELETE FROM menu_items
WHERE category_id IN (SELECT id FROM menu_categories WHERE active = FALSE);

DELETE FROM menu_categories
WHERE active = FALSE;
