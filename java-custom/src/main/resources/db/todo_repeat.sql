-- 已有待办表升级，保留所有历史日期和状态。新库直接使用 todo_management.sql。
SET @todo_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'biz_todo' AND column_name = 'repeat_type'),
    'SELECT 1',
    'ALTER TABLE biz_todo ADD COLUMN repeat_type VARCHAR(10) NOT NULL DEFAULT ''ONCE'' COMMENT ''ONCE 一次性 / WEEKLY 每周 / MONTHLY 每月'' AFTER status,
                         ADD INDEX idx_biz_todo_repeat_end (repeat_type, end_date)'
);
PREPARE todo_stmt FROM @todo_ddl;
EXECUTE todo_stmt;
DEALLOCATE PREPARE todo_stmt;
