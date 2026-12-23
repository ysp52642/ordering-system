-- ============================================================
-- V2__seed_data.sql - 預設管理員、4 組餐桌與 8 道測試餐點
-- ============================================================

-- 1. 預設管理員：admin / admin123 (BCrypt cost=10)
INSERT INTO admin_users (username, password_hash, display_name, role)
VALUES (
    'admin',
    '$2a$10$kOC1qER4aA1s/7.zZHAR1Of0X/aKnid3XzTnZZX6HasMg/xEEGyk6',
    '系統管理員',
    'ADMIN'
);

-- 2. 4 組餐桌
INSERT INTO dining_tables (table_code, table_name, capacity, status, qr_token) VALUES
    ('T01', 'A1 窗邊雙人桌', 2, 'AVAILABLE', 'qr-t01-window-01'),
    ('T02', 'A2 暖木四人桌', 4, 'AVAILABLE', 'qr-t02-timber-02'),
    ('T03', 'B1 開放吧台桌', 4, 'AVAILABLE', 'qr-t03-counter-03'),
    ('T04', 'VIP 獨立包廂',  8, 'AVAILABLE', 'qr-t04-private-04');

-- 3. 餐點分類
INSERT INTO menu_categories (id, name, sort_order, active) VALUES
    (1, '招牌主餐', 1, TRUE),
    (2, '精選小食', 2, TRUE),
    (3, '手作飲品', 3, TRUE),
    (4, '主廚甜點', 4, TRUE);

SELECT setval('menu_categories_id_seq', (SELECT MAX(id) FROM menu_categories));

-- 4. 8 道測試餐點（含 JSONB 動態規格選項）
INSERT INTO menu_items (category_id, name, description, base_price, image_url, options_schema, is_available, sort_order) VALUES
(
    1,
    '炙燒熟成牛排飯',
    '嚴選美國 Prime 翼板牛炙燒鎖汁，搭配越光米與秘製黑蒜醬汁。',
    320.00,
    'https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=800&q=80',
    '[
      {
        "groupId": "doneness",
        "name": "熟度選擇",
        "type": "SINGLE",
        "required": true,
        "choices": [
          {"choiceId": "medium_rare", "name": "五分熟（推薦）", "priceDelta": 0},
          {"choiceId": "medium", "name": "七分熟", "priceDelta": 0},
          {"choiceId": "well_done", "name": "全熟", "priceDelta": 0}
        ]
      },
      {
        "groupId": "addons",
        "name": "主餐加點",
        "type": "MULTIPLE",
        "required": false,
        "choices": [
          {"choiceId": "onsen_egg", "name": "溫泉蛋", "priceDelta": 30},
          {"choiceId": "extra_meat", "name": "肉量加倍", "priceDelta": 120},
          {"choiceId": "truffle_butter", "name": "黑松露奶油", "priceDelta": 45}
        ]
      }
    ]'::jsonb,
    TRUE,
    1
),
(
    1,
    '川味椒麻豚骨拉麵',
    '12 小時慢火熬製濃厚豚骨湯底，融合大紅袍花椒辣油與手工細麵。',
    260.00,
    'https://images.unsplash.com/photo-1569718212165-3a8278d5f624?auto=format&fit=crop&w=800&q=80',
    '[
      {
        "groupId": "spiciness",
        "name": "辣度調整",
        "type": "SINGLE",
        "required": true,
        "choices": [
          {"choiceId": "none", "name": "不辣原味", "priceDelta": 0},
          {"choiceId": "mild", "name": "微辣", "priceDelta": 0},
          {"choiceId": "medium", "name": "中辣", "priceDelta": 0},
          {"choiceId": "spicy", "name": "極致麻辣", "priceDelta": 15}
        ]
      },
      {
        "groupId": "noodle_firmness",
        "name": "麵條硬度",
        "type": "SINGLE",
        "required": true,
        "choices": [
          {"choiceId": "hard", "name": "偏硬", "priceDelta": 0},
          {"choiceId": "normal", "name": "適中", "priceDelta": 0},
          {"choiceId": "soft", "name": "偏軟", "priceDelta": 0}
        ]
      },
      {
        "groupId": "toppings",
        "name": "配料加點",
        "type": "MULTIPLE",
        "required": false,
        "choices": [
          {"choiceId": "soft_egg", "name": "溏心蛋", "priceDelta": 35},
          {"choiceId": "chashu", "name": "炙燒叉燒兩片", "priceDelta": 65},
          {"choiceId": "bamboo", "name": "秘製筍乾", "priceDelta": 30}
        ]
      }
    ]'::jsonb,
    TRUE,
    2
),
(
    1,
    '松露野菇奶油寬扁麵',
    '義大利黑松露醬拌炒綜合野菇與帕瑪森起司，香氣濃郁滑順。',
    280.00,
    'https://images.unsplash.com/photo-1473093295043-cdd812d0e601?auto=format&fit=crop&w=800&q=80',
    '[
      {
        "groupId": "portion",
        "name": "份量選擇",
        "type": "SINGLE",
        "required": true,
        "choices": [
          {"choiceId": "regular", "name": "標準份量", "priceDelta": 0},
          {"choiceId": "large", "name": "加麵升級", "priceDelta": 40}
        ]
      },
      {
        "groupId": "extras",
        "name": "風味加點",
        "type": "MULTIPLE",
        "required": false,
        "choices": [
          {"choiceId": "sous_vide_chicken", "name": "舒肥嫩雞胸", "priceDelta": 70},
          {"choiceId": "parmesan", "name": "現刨帕瑪森加量", "priceDelta": 25}
        ]
      }
    ]'::jsonb,
    TRUE,
    3
),
(
    2,
    '黃金酥炸唐揚雞',
    '去骨雞腿肉以清酒薑蒜醃漬 24 小時，外酥內嫩多汁。',
    160.00,
    'https://images.unsplash.com/photo-1562967914-608f82629710?auto=format&fit=crop&w=800&q=80',
    '[
      {
        "groupId": "sauce",
        "name": "沾醬選擇",
        "type": "SINGLE",
        "required": true,
        "choices": [
          {"choiceId": "tartar", "name": "手作塔塔醬", "priceDelta": 0},
          {"choiceId": "yuzu_pepper", "name": "柚子胡椒美乃滋", "priceDelta": 10},
          {"choiceId": "spicy_mayo", "name": "明太子辣醬", "priceDelta": 15}
        ]
      }
    ]'::jsonb,
    TRUE,
    4
),
(
    2,
    '松露帕瑪森脆薯',
    '現炸帶皮馬鈴薯條，淋上白松露橄欖油並撒上熟成起司。',
    130.00,
    'https://images.unsplash.com/photo-1573080496219-bb080dd4f877?auto=format&fit=crop&w=800&q=80',
    '[
      {
        "groupId": "dip",
        "name": "額外沾醬",
        "type": "MULTIPLE",
        "required": false,
        "choices": [
          {"choiceId": "truffle_aioli", "name": "松露蒜味蛋黃醬", "priceDelta": 25},
          {"choiceId": "cheese_dip", "name": "切達起司醬", "priceDelta": 25}
        ]
      }
    ]'::jsonb,
    TRUE,
    5
),
(
    3,
    '手沖莊園冷萃咖啡',
    '衣索比亞日曬單品豆低溫萃取 16 小時，帶有明亮柑橘與花香尾韻。',
    140.00,
    'https://images.unsplash.com/photo-1517701550927-30cf4ba1dba5?auto=format&fit=crop&w=800&q=80',
    '[
      {
        "groupId": "ice",
        "name": "冰塊調整",
        "type": "SINGLE",
        "required": true,
        "choices": [
          {"choiceId": "regular_ice", "name": "正常冰", "priceDelta": 0},
          {"choiceId": "less_ice", "name": "少冰", "priceDelta": 0},
          {"choiceId": "no_ice", "name": "去冰", "priceDelta": 0}
        ]
      },
      {
        "groupId": "milk",
        "name": "加選風味",
        "type": "MULTIPLE",
        "required": false,
        "choices": [
          {"choiceId": "oat_milk", "name": "加燕麥奶", "priceDelta": 25},
          {"choiceId": "espresso_shot", "name": "加一份濃縮", "priceDelta": 30}
        ]
      }
    ]'::jsonb,
    TRUE,
    6
),
(
    3,
    '宇治抹茶生乳拿鐵',
    '日本京都小山園抹茶粉現刷，融合北海道十勝鮮乳與微甜海鹽奶蓋。',
    155.00,
    'https://images.unsplash.com/photo-1515823064-d6e0c04616a7?auto=format&fit=crop&w=800&q=80',
    '[
      {
        "groupId": "temperature",
        "name": "溫度",
        "type": "SINGLE",
        "required": true,
        "choices": [
          {"choiceId": "iced", "name": "冰飲", "priceDelta": 0},
          {"choiceId": "hot", "name": "熱飲", "priceDelta": 0}
        ]
      },
      {
        "groupId": "sweetness",
        "name": "甜度",
        "type": "SINGLE",
        "required": true,
        "choices": [
          {"choiceId": "sugar_free", "name": "無糖", "priceDelta": 0},
          {"choiceId": "slight_sweet", "name": "微糖（推薦）", "priceDelta": 0},
          {"choiceId": "half_sweet", "name": "半糖", "priceDelta": 0}
        ]
      },
      {
        "groupId": "drink_addons",
        "name": "配料加點",
        "type": "MULTIPLE",
        "required": false,
        "choices": [
          {"choiceId": "red_bean", "name": "蜜紅豆", "priceDelta": 20},
          {"choiceId": "cheese_foam", "name": "海鹽芝士奶蓋", "priceDelta": 25}
        ]
      }
    ]'::jsonb,
    TRUE,
    7
),
(
    4,
    '焦糖流心巴斯克乳酪蛋糕',
    '高溫烘烤焦香表層搭配半熟流心乳酪內餡，入口即化。',
    165.00,
    'https://images.unsplash.com/photo-1533134242443-d4fd215305ad?auto=format&fit=crop&w=800&q=80',
    '[
      {
        "groupId": "dessert_addon",
        "name": "甜點配料",
        "type": "MULTIPLE",
        "required": false,
        "choices": [
          {"choiceId": "vanilla_gelato", "name": "香草冰淇淋球", "priceDelta": 45},
          {"choiceId": "berry_compote", "name": "手作綜合莓果醬", "priceDelta": 30}
        ]
      }
    ]'::jsonb,
    TRUE,
    8
);
