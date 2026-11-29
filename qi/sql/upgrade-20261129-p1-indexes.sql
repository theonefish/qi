-- P1 性能优化索引（2026-11-29，配套 docs/优化规划.md C3）
-- 在既有库上执行；新库直接用最新 init.sql（已同步）。

-- 1) behavior_event：行为上报会话内去重按 (anonymous_id, visit_id, event_type) 组合 COUNT，
--    事件表增长后无索引会逐条全表扫描
ALTER TABLE behavior_event
    ADD INDEX idx_anon_visit_type (anonymous_id, visit_id, event_type);

-- 2) artifact：App 列表按 状态 + 创建时间 倒序分页
ALTER TABLE artifact
    ADD INDEX idx_status_create (status, create_time);

-- 3) cultural_product：同上（文创商城列表）
ALTER TABLE cultural_product
    ADD INDEX idx_status_create (status, create_time);
