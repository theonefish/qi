-- =====================================================================
-- 2026-11-30 文创商品演示数据（8 件）
-- 用途：把 static/seed/products 下的 8 张演示图作为文创商品，供小程序「文创」页展示
-- 说明：
--   1) 类别沿用 init.sql 已内置的 4 个字典项，缺失时补建
--   2) 商品直接发布（status = 1），购买方式用 contact 说明（无外链，详情页显示「联系商家」）
--   3) 幂等：按商品名称判重，重复执行不会产生重复数据
--   4) 执行方式：mysql -uroot -p --default-character-set=utf8mb4 shuqi_cloud_museum < upgrade-20261130-demo-products.sql
-- =====================================================================

INSERT IGNORE INTO product_category (name, sort_order) VALUES
    ('漆器摆件', 10),
    ('文房用具', 20),
    ('首饰配饰', 30),
    ('日用器皿', 40);

-- 1. 云纹黑漆首饰盒（漆器摆件）
INSERT INTO cultural_product
    (category_id, name, brief, description, main_image_url, images, display_price,
     purchase_url, contact, image_auth_note, sort_order, status)
SELECT c.id,
       '云纹黑漆首饰盒',
       '黑漆描金云纹，一匣收尽细软',
       '<p>整木髹漆，盒盖以金漆描出流云纹样，开合处以铜扣相连。可收纳首饰、印章与文房小件，静置于案头亦是陈设。</p><p>漆器忌暴晒与久浸，日常以软布轻拭即可。</p>',
       '/seed/products/cloud-pattern-lacquer-box.png',
       NULL,
       '￥268',
       NULL,
       '本馆仅作展示与购买引导，请联系馆内工作人员咨询购买',
       '演示素材：AI 生成图片，仅用于项目展示',
       10, 1
FROM product_category c
WHERE c.name = '漆器摆件' AND c.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM cultural_product p WHERE p.name = '云纹黑漆首饰盒' AND p.deleted = 0);

-- 2. 朱漆云纹托盘（日用器皿）
INSERT INTO cultural_product
    (category_id, name, brief, description, main_image_url, images, display_price,
     purchase_url, contact, image_auth_note, sort_order, status)
SELECT c.id,
       '朱漆云纹托盘',
       '朱漆描金，茶席待客的体面',
       '<p>朱红漆面以金线描云，四角微翘便于端持。可作茶盘、果盘，也适合陈列小件器物。</p><p>避免长时间承放滚烫器皿，清洁后请擦干水分。</p>',
       '/seed/products/red-cloud-lacquer-tray.png',
       NULL,
       '￥198',
       NULL,
       '本馆仅作展示与购买引导，请联系馆内工作人员咨询购买',
       '演示素材：AI 生成图片，仅用于项目展示',
       20, 1
FROM product_category c
WHERE c.name = '日用器皿' AND c.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM cultural_product p WHERE p.name = '朱漆云纹托盘' AND p.deleted = 0);

-- 3. 黑红漆束口碗（日用器皿）
INSERT INTO cultural_product
    (category_id, name, brief, description, main_image_url, images, display_price,
     purchase_url, contact, image_auth_note, sort_order, status)
SELECT c.id,
       '黑红漆束口碗',
       '外黑内朱，日常餐桌的一抹漆光',
       '<p>外壁黑漆、内壁朱漆，束口造型收拢香气。盛饭、盛汤都合手，是成都漆艺最常见的日用器型。</p><p>请勿放入洗碗机或微波炉。</p>',
       '/seed/products/black-red-lacquer-bowl.png',
       NULL,
       '￥168',
       NULL,
       '本馆仅作展示与购买引导，请联系馆内工作人员咨询购买',
       '演示素材：AI 生成图片，仅用于项目展示',
       30, 1
FROM product_category c
WHERE c.name = '日用器皿' AND c.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM cultural_product p WHERE p.name = '黑红漆束口碗' AND p.deleted = 0);

-- 4. 酒红漆珠手串（首饰配饰）
INSERT INTO cultural_product
    (category_id, name, brief, description, main_image_url, images, display_price,
     purchase_url, contact, image_auth_note, sort_order, status)
SELECT c.id,
       '酒红漆珠手串',
       '酒红漆珠，腕间一点古意',
       '<p>多颗漆珠手工串制，酒红底色上点染云纹，光泽温润。松紧适度，男女皆可佩戴。</p><p>避免与香水、酒精直接接触。</p>',
       '/seed/products/burgundy-lacquer-bead-bracelet.png',
       NULL,
       '￥128',
       NULL,
       '本馆仅作展示与购买引导，请联系馆内工作人员咨询购买',
       '演示素材：AI 生成图片，仅用于项目展示',
       40, 1
FROM product_category c
WHERE c.name = '首饰配饰' AND c.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM cultural_product p WHERE p.name = '酒红漆珠手串' AND p.deleted = 0);

-- 5. 云纹螺钿耳饰（首饰配饰）
INSERT INTO cultural_product
    (category_id, name, brief, description, main_image_url, images, display_price,
     purchase_url, contact, image_auth_note, sort_order, status)
SELECT c.id,
       '云纹螺钿耳饰',
       '螺钿虹彩，随光流转的花瓣',
       '<p>以贝壳薄片拼出花瓣与云纹，嵌入漆面后打磨平整，转动时泛起虹彩。配银针，轻巧不坠耳。</p><p>请避免磕碰与拉扯。</p>',
       '/seed/products/iridescent-floral-earrings.png',
       NULL,
       '￥158',
       NULL,
       '本馆仅作展示与购买引导，请联系馆内工作人员咨询购买',
       '演示素材：AI 生成图片，仅用于项目展示',
       50, 1
FROM product_category c
WHERE c.name = '首饰配饰' AND c.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM cultural_product p WHERE p.name = '云纹螺钿耳饰' AND p.deleted = 0);

-- 6. 金竹纹漆书签（三枚装）（文房用具）
INSERT INTO cultural_product
    (category_id, name, brief, description, main_image_url, images, display_price,
     purchase_url, contact, image_auth_note, sort_order, status)
SELECT c.id,
       '金竹纹漆书签（三枚装）',
       '一盒三枚，赠书自用皆宜',
       '<p>三枚一组，漆面以金漆绘竹叶纹，薄而有韧性，夹在书页间不伤纸。</p><p>随附纸盒包装，适合作小型伴手礼。</p>',
       '/seed/products/gold-bamboo-bookmark-trio.png',
       NULL,
       '￥88',
       NULL,
       '本馆仅作展示与购买引导，请联系馆内工作人员咨询购买',
       '演示素材：AI 生成图片，仅用于项目展示',
       60, 1
FROM product_category c
WHERE c.name = '文房用具' AND c.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM cultural_product p WHERE p.name = '金竹纹漆书签（三枚装）' AND p.deleted = 0);

-- 7. 大理石纹漆镇尺（文房用具）
INSERT INTO cultural_product
    (category_id, name, brief, description, main_image_url, images, display_price,
     purchase_url, contact, image_auth_note, sort_order, status)
SELECT c.id,
       '大理石纹漆镇尺',
       '漆流成纹，压纸也压得住心气',
       '<p>漆液在板上自然流动形成类似大理石的水墨纹理，每一件纹路都不相同。压纸、压书页皆宜。</p><p>表面已做哑光处理，握持不留指纹。</p>',
       '/seed/products/marbled-lacquer-paperweight.png',
       NULL,
       '￥138',
       NULL,
       '本馆仅作展示与购买引导，请联系馆内工作人员咨询购买',
       '演示素材：AI 生成图片，仅用于项目展示',
       70, 1
FROM product_category c
WHERE c.name = '文房用具' AND c.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM cultural_product p WHERE p.name = '大理石纹漆镇尺' AND p.deleted = 0);

-- 8. 黑底螺钿竹叶盘（漆器摆件）
INSERT INTO cultural_product
    (category_id, name, brief, description, main_image_url, images, display_price,
     purchase_url, contact, image_auth_note, sort_order, status)
SELECT c.id,
       '黑底螺钿竹叶盘',
       '黑底螺钿，竹叶在光里闪',
       '<p>黑漆为底，嵌入螺钿裁出的竹叶，光线下闪出青蓝光泽。可作摆盘、首饰盘或墙面挂饰。</p><p>陈列时避免强光长时间直射。</p>',
       '/seed/products/shell-inlay-bamboo-plate.png',
       NULL,
       '￥218',
       NULL,
       '本馆仅作展示与购买引导，请联系馆内工作人员咨询购买',
       '演示素材：AI 生成图片，仅用于项目展示',
       80, 1
FROM product_category c
WHERE c.name = '漆器摆件' AND c.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM cultural_product p WHERE p.name = '黑底螺钿竹叶盘' AND p.deleted = 0);
