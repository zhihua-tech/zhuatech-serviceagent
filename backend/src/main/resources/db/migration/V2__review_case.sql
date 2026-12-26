-- 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
-- One case per unit, business key and accounting day. Closed cases remain addressable.
CREATE TABLE ops_case (
    case_id VARCHAR(36) PRIMARY KEY,
    unit_code VARCHAR(32) NOT NULL,
    record_id VARCHAR(80) NOT NULL,
    record_key VARCHAR(80) NOT NULL,
    business_date DATE NOT NULL,
    state VARCHAR(16) NOT NULL,
    severity VARCHAR(12) NOT NULL,
    opened_by VARCHAR(32) NOT NULL,
    owner_name VARCHAR(32) NOT NULL,
    due_on DATE NOT NULL,
    revision INT NOT NULL,
    created_ms BIGINT NOT NULL,
    updated_ms BIGINT NOT NULL,
    CONSTRAINT uk_ops_day UNIQUE(unit_code, business_date, record_key),
    CONSTRAINT fk_ops_unit FOREIGN KEY (unit_code) REFERENCES serviceagent_operating_unit(code),
    CONSTRAINT ck_ops_state CHECK (state IN ('OPEN', 'PENDING', 'RETURNED', 'CLOSED')),
    CONSTRAINT ck_ops_severity CHECK (severity IN ('HOLD', 'REVIEW'))
);
CREATE INDEX idx_ops_owner ON ops_case(owner_name, state, due_on, case_id);
CREATE INDEX idx_ops_state ON ops_case(state, due_on, case_id);
CREATE INDEX idx_ops_scope ON ops_case(unit_code, state, due_on, case_id);

CREATE TABLE ops_case_event (
    case_id VARCHAR(36) NOT NULL,
    revision INT NOT NULL,
    action_code VARCHAR(16) NOT NULL,
    actor_name VARCHAR(32) NOT NULL,
    from_state VARCHAR(16) NOT NULL,
    to_state VARCHAR(16) NOT NULL,
    action_note VARCHAR(800) NOT NULL,
    action_ms BIGINT NOT NULL,
    evidence TEXT,
    PRIMARY KEY (case_id, revision),
    CONSTRAINT fk_ops_event FOREIGN KEY (case_id) REFERENCES ops_case(case_id)
);
