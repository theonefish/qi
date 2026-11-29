-- =============================================================
-- 升级脚本：意见反馈表（2026-11-21）
-- 访客提交反馈，管理员回复。全新环境直接执行最新 init.sql。
-- =============================================================

USE shuqi_cloud_museum;

CREATE TABLE feedback (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    anonymous_id VARCHAR(64)  NOT NULL COMMENT '访客匿名标识',
    contact      VARCHAR(100) NULL COMMENT '联系方式（选填，如微信号/手机号）',
    content      VARCHAR(1000) NOT NULL COMMENT '反馈内容（10-1000 字）',
    reply        VARCHAR(500) NULL COMMENT '管理员回复',
    status       TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待处理 / 1 已回复',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_anon (anonymous_id),
    KEY idx_status (status)
) ENGINE = InnoDB COMMENT = '意见反馈';
