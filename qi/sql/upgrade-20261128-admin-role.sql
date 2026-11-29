-- =============================================================
-- 管理员角色增量脚本（多管理员 + 超级管理员权限）
-- 适用：已在运行的 shuqi_cloud_museum 库，不影响既有数据
-- 执行：mysql -uroot -p shuqi_cloud_museum < upgrade-20261128-admin-role.sql
-- =============================================================

USE shuqi_cloud_museum;

-- 1. 新增角色字段：0 普通管理员 / 1 超级管理员
ALTER TABLE admin_user
    ADD COLUMN role TINYINT NOT NULL DEFAULT 0 COMMENT '角色：0 普通管理员 / 1 超级管理员' AFTER display_name;

-- 2. 已有默认管理员提升为超级管理员，避免升级后无人能管理账号
UPDATE admin_user SET role = 1 WHERE username = 'admin';
