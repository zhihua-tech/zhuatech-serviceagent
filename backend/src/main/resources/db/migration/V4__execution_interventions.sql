-- 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
-- Existing work records start at revision zero. No synthetic activity is inserted.
CREATE TABLE ops_intervention (
    order_id BIGINT NOT NULL,
    revision INT NOT NULL,
    event_kind VARCHAR(16) NOT NULL,
    old_status VARCHAR(20) NOT NULL,
    new_status VARCHAR(20) NOT NULL,
    old_unit_id BIGINT NOT NULL,
    next_unit_id BIGINT NOT NULL,
    old_due DATE NOT NULL,
    next_due DATE NOT NULL,
    old_plan INT NOT NULL,
    next_plan INT NOT NULL,
    note VARCHAR(200) NOT NULL,
    operator_id BIGINT NOT NULL,
    changed_ms BIGINT NOT NULL,
    PRIMARY KEY(order_id,revision),
    CONSTRAINT ck_int_rev CHECK(revision>0 AND old_plan>0 AND next_plan>0),
    CONSTRAINT fk_int_order FOREIGN KEY(order_id) REFERENCES serviceagent_work_record(id),
    CONSTRAINT fk_int_actor FOREIGN KEY(operator_id) REFERENCES serviceagent_user(id),
    CONSTRAINT fk_int_source FOREIGN KEY(old_unit_id) REFERENCES serviceagent_operating_unit(id),
    CONSTRAINT fk_int_target FOREIGN KEY(next_unit_id) REFERENCES serviceagent_operating_unit(id)
);
CREATE INDEX idx_int_operators ON ops_intervention(operator_id, changed_ms);
CREATE INDEX idx_int_types ON ops_intervention(event_kind, changed_ms, order_id);
ALTER TABLE ops_receipt ADD COLUMN reported_plan INT NULL;
UPDATE ops_receipt SET reported_plan=(SELECT w.planned_qty FROM serviceagent_work_record w WHERE w.id=ops_receipt.order_id) WHERE reported_plan IS NULL;
