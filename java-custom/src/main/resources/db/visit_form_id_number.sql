-- 身份证号可能以 X 结尾，字段类型与 visitor_apply.id_number 保持一致。
ALTER TABLE visit_form
    MODIFY COLUMN id_number VARCHAR(20) NULL DEFAULT NULL;
