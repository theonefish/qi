-- =============================================================
-- 文创商品增量脚本（对应主文档 v0.8 FR-13 / ADM-15）
-- 适用：已在运行的 shuqi_cloud_museum 库，不影响既有数据
-- 执行：mysql -uroot -p shuqi_cloud_museum < upgrade-20261126-cultural-product.sql
-- =============================================================

USE shuqi_cloud_museum;

-- 1. 商品类别字典
CREATE TABLE IF NOT EXISTS product_category (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    name        VARCHAR(50) NOT NULL COMMENT '类别名称',
    sort_order  INT         NOT NULL DEFAULT 0,
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name)
) ENGINE = InnoDB COMMENT = '文创商品类别字典';

-- 2. 文创商品
CREATE TABLE IF NOT EXISTS cultural_product (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    category_id     BIGINT       NOT NULL COMMENT '类别（product_category 字典）',
    name            VARCHAR(100) NOT NULL COMMENT '商品名称',
    brief           VARCHAR(300) NULL COMMENT '简短介绍（列表展示）',
    description     LONGTEXT     NULL COMMENT '详细介绍（富文本 HTML）',
    main_image_url  VARCHAR(500) NULL COMMENT '主图（发布时必填）',
    images          LONGTEXT     NULL COMMENT '图片组：逗号分隔的图片地址',
    display_price   VARCHAR(50)  NULL COMMENT '展示价格（选填，文本，如 ￥128）',
    purchase_url    VARCHAR(500) NULL COMMENT '外部购买链接（与联系方式二选一）',
    contact         VARCHAR(200) NULL COMMENT '商家联系方式或购买说明',
    image_auth_note VARCHAR(500) NULL COMMENT '图片来源与授权说明（发布时必填）',
    sort_order      INT          NOT NULL DEFAULT 0 COMMENT '展示顺序',
    status          TINYINT      NOT NULL DEFAULT 0 COMMENT '0 草稿 / 1 已发布 / 2 已下架',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_category (category_id),
    KEY idx_status (status)
) ENGINE = InnoDB COMMENT = '文创商品';

-- 3. 已存在的表同步为可空：草稿阶段允许资料不完整，必填判断由发布校验承担
ALTER TABLE cultural_product
    MODIFY COLUMN main_image_url VARCHAR(500) NULL COMMENT '主图（发布时必填）',
    MODIFY COLUMN image_auth_note VARCHAR(500) NULL COMMENT '图片来源与授权说明（发布时必填）';

-- 4. 初始类别（重复执行安全）
INSERT IGNORE INTO product_category (name, sort_order) VALUES
    ('漆器摆件', 10),
    ('文房用具', 20),
    ('首饰配饰', 30),
    ('日用器皿', 40);
