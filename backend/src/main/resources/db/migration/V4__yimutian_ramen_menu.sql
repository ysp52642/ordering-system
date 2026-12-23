-- ============================================================
-- V4__yimutian_ramen_menu.sql - 更新為「一畝田手工拉麵」完整菜單（6 分類 / 71 道餐點）
-- ============================================================

-- 1. 安全清除舊測試餐點與分類（若已被歷史訂單引用則改為下架停用，避免外鍵衝突）
DELETE FROM menu_items
WHERE id NOT IN (SELECT DISTINCT menu_item_id FROM order_items);

UPDATE menu_items
SET is_available = FALSE, updated_at = NOW();

DELETE FROM menu_categories
WHERE id NOT IN (SELECT DISTINCT category_id FROM menu_items);

UPDATE menu_categories
SET active = FALSE;

-- 2. 新增「一畝田手工拉麵」6 大分類
INSERT INTO menu_categories (name, sort_order, active) VALUES
    ('手工拉麵類',   1, TRUE),
    ('傳統麵類',     2, TRUE),
    ('餃類及其他',   3, TRUE),
    ('湯品',         4, TRUE),
    ('滷味系列',     5, TRUE),
    ('涼拌小菜系列', 6, TRUE);

-- 3. 寫入全部 71 道餐點與對應客製化規格（JSONB）
WITH
cat AS (
    SELECT
        MAX(CASE WHEN name = '手工拉麵類'   THEN id END) AS ramen_id,
        MAX(CASE WHEN name = '傳統麵類'     THEN id END) AS trad_id,
        MAX(CASE WHEN name = '餃類及其他'   THEN id END) AS dumpling_id,
        MAX(CASE WHEN name = '湯品'         THEN id END) AS soup_id,
        MAX(CASE WHEN name = '滷味系列'     THEN id END) AS braised_id,
        MAX(CASE WHEN name = '涼拌小菜系列' THEN id END) AS cold_id
    FROM menu_categories
    WHERE active = TRUE
),
opts AS (
    SELECT
        -- 麵類共用規格：份量、辣度、客製調整
        '[
          {
            "groupId": "portion",
            "name": "份量選擇",
            "type": "SINGLE",
            "required": true,
            "choices": [
              {"choiceId": "regular", "name": "標準份量", "priceDelta": 0},
              {"choiceId": "add_noodle", "name": "加麵", "priceDelta": 15}
            ]
          },
          {
            "groupId": "spiciness",
            "name": "辣度調整",
            "type": "SINGLE",
            "required": true,
            "choices": [
              {"choiceId": "none", "name": "不辣", "priceDelta": 0},
              {"choiceId": "mild", "name": "小辣", "priceDelta": 0},
              {"choiceId": "medium", "name": "中辣", "priceDelta": 0},
              {"choiceId": "hot", "name": "大辣", "priceDelta": 0}
            ]
          },
          {
            "groupId": "custom",
            "name": "客製調整",
            "type": "MULTIPLE",
            "required": false,
            "choices": [
              {"choiceId": "no_scallion", "name": "不要蔥花", "priceDelta": 0},
              {"choiceId": "no_pickled_mustard", "name": "不要酸菜", "priceDelta": 0},
              {"choiceId": "add_egg", "name": "加滷蛋", "priceDelta": 15}
            ]
          }
        ]'::jsonb AS noodle_opts,

        -- 餃類規格
        '[
          {
            "groupId": "spiciness",
            "name": "辣度／沾醬",
            "type": "SINGLE",
            "required": true,
            "choices": [
              {"choiceId": "none", "name": "不辣原味", "priceDelta": 0},
              {"choiceId": "mild", "name": "加小辣", "priceDelta": 0},
              {"choiceId": "hot", "name": "加大辣", "priceDelta": 0}
            ]
          },
          {
            "groupId": "custom",
            "name": "客製調整",
            "type": "MULTIPLE",
            "required": false,
            "choices": [
              {"choiceId": "no_scallion", "name": "不要蔥花", "priceDelta": 0},
              {"choiceId": "extra_sauce", "name": "多沾醬", "priceDelta": 0}
            ]
          }
        ]'::jsonb AS dumpling_opts,

        -- 燙青菜規格
        '[
          {
            "groupId": "veggie_custom",
            "name": "口味調整",
            "type": "MULTIPLE",
            "required": false,
            "choices": [
              {"choiceId": "no_garlic", "name": "不要蒜泥", "priceDelta": 0},
              {"choiceId": "no_sauce", "name": "清燙不淋醬", "priceDelta": 0},
              {"choiceId": "add_chili", "name": "加辣", "priceDelta": 0}
            ]
          }
        ]'::jsonb AS veggie_opts,

        -- 湯品規格
        '[
          {
            "groupId": "soup_custom",
            "name": "客製調整",
            "type": "MULTIPLE",
            "required": false,
            "choices": [
              {"choiceId": "no_scallion", "name": "不要蔥花", "priceDelta": 0},
              {"choiceId": "add_pepper", "name": "多胡椒", "priceDelta": 0},
              {"choiceId": "add_chili", "name": "加辣油", "priceDelta": 0}
            ]
          }
        ]'::jsonb AS soup_opts,

        -- 滷味規格
        '[
          {
            "groupId": "braised_spice",
            "name": "辣度選擇",
            "type": "SINGLE",
            "required": true,
            "choices": [
              {"choiceId": "none", "name": "不辣", "priceDelta": 0},
              {"choiceId": "mild", "name": "小辣", "priceDelta": 0},
              {"choiceId": "hot", "name": "大辣", "priceDelta": 0}
            ]
          },
          {
            "groupId": "braised_custom",
            "name": "配料調整",
            "type": "MULTIPLE",
            "required": false,
            "choices": [
              {"choiceId": "no_scallion", "name": "不要蔥花", "priceDelta": 0},
              {"choiceId": "add_pickled", "name": "加酸菜", "priceDelta": 0},
              {"choiceId": "less_sauce", "name": "醬油膏少許", "priceDelta": 0}
            ]
          }
        ]'::jsonb AS braised_opts,

        -- 涼拌小菜規格
        '[
          {
            "groupId": "cold_custom",
            "name": "口味備註",
            "type": "MULTIPLE",
            "required": false,
            "choices": [
              {"choiceId": "add_chili", "name": "另附辣椒", "priceDelta": 0},
              {"choiceId": "no_cilantro", "name": "不要香菜／蔥", "priceDelta": 0}
            ]
          }
        ]'::jsonb AS cold_opts
)
INSERT INTO menu_items (category_id, name, description, base_price, image_url, options_schema, is_available, sort_order)

-- ==================== 1. 手工拉麵類（16 道） ====================
SELECT cat.ramen_id, v.name, v.description, v.price, NULL, opts.noodle_opts, TRUE, v.sort_order
FROM cat, opts, (VALUES
    ('清燉牛肉拉麵',   '慢火清燉甘醇牛肉湯頭，搭配Q彈手工拉麵。', 130.00, 1),
    ('酸菜牛肉拉麵',   '招牌牛肉拉麵佐古早味炒酸菜，酸香開胃。',   130.00, 2),
    ('牛肉拉麵',       '濃郁紅燒牛肉湯頭與軟嫩牛肉塊，搭配手工拉麵。', 130.00, 3),
    ('牛肉(乾)拉麵',   '秘製牛肉滷汁拌勻彈牙手工拉麵，香氣四溢。', 130.00, 4),
    ('牛湯拉麵',       '香濃牛肉原湯搭配現煮手工拉麵。',           90.00,  5),
    ('咖哩餛飩拉麵',   '濃郁日式咖哩風味結合飽滿鮮肉餛飩與手工拉麵。', 90.00, 6),
    ('清香魚拉麵',     '清甜鮮美魚片湯頭搭配手工拉麵，爽口不膩。', 90.00,  7),
    ('大餛飩拉麵',     '手工現包大顆鮮肉餛飩搭配彈牙拉麵。',       80.00,  8),
    ('榨菜肉絲拉麵',   '爽脆榨菜炒肉絲佐清甜大骨湯與手工拉麵。',   70.00,  9),
    ('酸辣湯拉麵',     '豐富配料現勾芡酸辣湯頭搭配手工拉麵。',     70.00,  10),
    ('皮蛋辣醬拉麵',   '香濃皮蛋融合特製辣醬乾拌手工拉麵，層次豐富。', 90.00, 11),
    ('炸醬拉麵',       '古法慢炒豆干肉燥炸醬拌手工拉麵。',         70.00,  12),
    ('麻醬拉麵',       '香醇芝麻醬現拌手工拉麵，濃郁滑順。',       70.00,  13),
    ('麻辣拉麵',       '花椒香麻湯底搭配手工拉麵，暖胃過癮。',     70.00,  14),
    ('黑胡椒拉麵',     '現炒黑胡椒醬汁拌手工拉麵，微辣夠味。',     70.00,  15),
    ('義大利肉醬拉麵', '番茄燉煮義式肉醬遇上台式手工拉麵。',       70.00,  16)
) AS v(name, description, price, sort_order)

UNION ALL

-- ==================== 2. 傳統麵類（18 道） ====================
SELECT cat.trad_id, v.name, v.description, v.price, NULL, opts.noodle_opts, TRUE, v.sort_order
FROM cat, opts, (VALUES
    ('清燉牛肉麵',   '清燉牛骨甘甜湯頭搭配傳統細麵。',             130.00, 17),
    ('酸菜牛肉麵',   '紅燒牛肉麵加入香氣十足的手炒酸菜。',         130.00, 18),
    ('牛肉麵',       '經典紅燒湯頭與厚切燉牛肉，搭配傳統麵條。',   130.00, 19),
    ('牛肉(乾)麵',   '特製牛肉原汁乾拌傳統麵條，肉香濃郁。',       130.00, 20),
    ('牛湯麵',       '濃醇牛肉湯頭搭配傳統細麵。',                 90.00,  21),
    ('咖哩餛飩麵',   '特製咖哩風味搭配手工大餛飩與傳統麵條。',     90.00,  22),
    ('清香魚麵',     '鮮甜清香魚片湯頭搭配傳統麵條。',             90.00,  23),
    ('大餛飩麵',     '飽滿鮮肉大餛飩搭配清湯傳統麵。',             80.00,  24),
    ('榨菜肉絲麵',   '經典榨菜肉絲清爽湯麵。',                     70.00,  25),
    ('酸辣湯麵',     '道地酸辣湯搭配傳統麵條，份量十足。',         70.00,  26),
    ('皮蛋辣醬麵',   '濃郁皮蛋與特製香辣醬拌傳統麵條。',           90.00,  27),
    ('炸醬麵',       '傳統古早味炸醬乾拌麵。',                     70.00,  28),
    ('麻醬麵',       '特製香濃芝麻醬乾拌傳統麵。',                 70.00,  29),
    ('麻辣麵',       '香麻帶勁川味湯底搭配傳統麵條。',             70.00,  30),
    ('黑胡椒麵',     '香濃黑胡椒肉醬乾拌傳統麵。',                 70.00,  31),
    ('義大利肉醬麵', '酸甜濃郁番茄肉醬拌傳統麵條。',               70.00,  32),
    ('陽春麵(湯)',   '懷舊油蔥肉燥清湯陽春麵。',                   45.00,  33),
    ('陽春乾麵',     '古早味油蔥醬汁拌陽春乾麵。',                 45.00,  34)
) AS v(name, description, price, sort_order)

UNION ALL

-- ==================== 3. 餃類及其他（4 道） ====================
SELECT
    cat.dumpling_id,
    v.name,
    v.description,
    v.price,
    NULL,
    CASE WHEN v.name = '燙青菜' THEN opts.veggie_opts ELSE opts.dumpling_opts END,
    TRUE,
    v.sort_order
FROM cat, opts, (VALUES
    ('水餃(10粒)', '手工現包高麗菜鮮肉水餃，皮Q餡滿（10粒）。', 70.00, 35),
    ('蒸餃(10粒)', '現點現蒸薄皮多汁手工蒸餃（10粒）。',        80.00, 36),
    ('紅油抄手',   '鮮肉大餛飩淋上特製香麻紅油與烏醋。',        55.00, 37),
    ('燙青菜',     '當季新鮮時蔬川燙，淋上古早味肉燥蒜醬。',    45.00, 38)
) AS v(name, description, price, sort_order)

UNION ALL

-- ==================== 4. 湯品（7 道） ====================
SELECT cat.soup_id, v.name, v.description, v.price, NULL, opts.soup_opts, TRUE, v.sort_order
FROM cat, opts, (VALUES
    ('清燉牛肉湯', '慢火熬煮清爽鮮甜清燉牛肉湯。',   100.00, 39),
    ('牛肉湯',     '經典濃郁紅燒原汁牛肉湯。',       100.00, 40),
    ('大餛飩湯',   '皮薄餡足手工大餛飩清湯。',       55.00,  41),
    ('香菇貢丸湯', 'Q彈多汁新竹香菇貢丸搭配大骨清湯。', 40.00, 42),
    ('榨菜肉絲湯', '爽口榨菜與嫩肉絲清湯。',         30.00,  43),
    ('酸辣湯',     '木耳、豆腐、筍絲與蛋花現煮酸辣湯。', 35.00, 44),
    ('蛋花湯',     '現打滑嫩蛋花清湯。',             30.00,  45)
) AS v(name, description, price, sort_order)

UNION ALL

-- ==================== 5. 滷味系列（13 道） ====================
SELECT cat.braised_id, v.name, v.description, v.price, NULL, opts.braised_opts, TRUE, v.sort_order
FROM cat, opts, (VALUES
    ('蛋(1顆)',       '秘製老滷慢煮入味滷蛋（1顆）。',     15.00, 46),
    ('海帶(2個)',     '軟嫩入味傳統滷海帶（2個）。',       25.00, 47),
    ('豆皮(2塊)',     '吸飽滷汁香氣十足豆皮（2塊）。',     25.00, 48),
    ('豬頭皮',        '膠質豐富微脆彈牙現切豬頭皮。',      35.00, 49),
    ('豬耳朵',        '爽脆軟骨與Q彈外皮兼具的滷豬耳朵。', 40.00, 50),
    ('豬皮(假日)',    '假日限定Q嫩滿滿膠原蛋白滷豬皮。',   35.00, 51),
    ('豆干',          '手工滷製孔洞吸汁傳統豆干。',        25.00, 52),
    ('鴨翅',          '慢火滷透肉質緊實彈牙鴨翅。',        25.00, 53),
    ('鴨頭',          '越啃越香經典老滷鴨頭。',            35.00, 54),
    ('牛肉(1份2兩)',  '切片秘製滷牛腱（1份2兩）。',        90.00, 55),
    ('牛肚(1份2兩)',  '彈脆入味老滷金錢牛肚（1份2兩）。',  90.00, 56),
    ('胗(1份)',       '爽脆不腥老滷鴨胗（1份）。',         70.00, 57),
    ('大腸(1份2兩)',  '處理乾淨滷至軟嫩噴香大腸頭（1份2兩）。', 70.00, 58)
) AS v(name, description, price, sort_order)

UNION ALL

-- ==================== 6. 涼拌小菜系列（13 道） ====================
SELECT cat.cold_id, v.name, v.description, v.price, NULL, opts.cold_opts, TRUE, v.sort_order
FROM cat, opts, (VALUES
    ('涼拌豬肝',   '鮮嫩無腥味特製醬汁涼拌粉肝。',     40.00, 59),
    ('皮蛋豆腐',   '嫩豆腐佐Q彈皮蛋、柴魚片與醬油膏。', 40.00, 60),
    ('炒豆干',     '大火快炒鹹香下飯豆干小菜。',       30.00, 61),
    ('花生',       '香軟入味古早味滷花生。',           30.00, 62),
    ('木耳',       '清爽脆口醋溜涼拌黑木耳。',         30.00, 63),
    ('四季豆',     '翠綠清脆涼拌四季豆。',             30.00, 64),
    ('小黃瓜',     '蒜香酸甜冰涼脆口拍黃瓜。',         30.00, 65),
    ('牛蒡絲',     '香甜微脆日式芝麻牛蒡絲。',         30.00, 66),
    ('洋蔥',       '冰鎮去辛和風柴魚涼拌洋蔥。',       30.00, 67),
    ('涼拌青木瓜', '酸甜爽脆開胃涼拌青木瓜絲。',       30.00, 68),
    ('麻醬花椰菜', '川燙翠綠花椰菜淋上香濃芝麻醬。',   30.00, 69),
    ('大頭菜',     '清脆爽口醃漬涼拌大頭菜。',         30.00, 70),
    ('涼拌干絲',   '經典麻油芹菜清爽涼拌豆干絲。',     30.00, 71)
) AS v(name, description, price, sort_order);
