-- 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
CREATE TABLE ops_receipt (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  actor_id BIGINT NOT NULL,
  submission_key VARCHAR(36) NOT NULL,
  order_id BIGINT NOT NULL,
  stage_label VARCHAR(50) NOT NULL,
  valid_qty INT NOT NULL,
  issue_qty INT NOT NULL,
  explanation VARCHAR(200),
  initial_done INT NOT NULL,
  initial_issues INT NOT NULL,
  initial_status VARCHAR(20) NOT NULL,
  final_done INT NOT NULL,
  final_issues INT NOT NULL,
  final_status VARCHAR(20) NOT NULL,
  recorded_ms BIGINT NOT NULL,
  CONSTRAINT uk_ops_receipt UNIQUE(actor_id, submission_key),
  CONSTRAINT fk_ops_receipt_order FOREIGN KEY (order_id) REFERENCES serviceagent_work_record(id),
  CONSTRAINT fk_ops_receipt_user FOREIGN KEY (actor_id) REFERENCES serviceagent_user(id),
  CONSTRAINT ck_ops_receipt_counts CHECK (valid_qty>0 AND issue_qty>=0 AND final_done=initial_done+valid_qty
     AND final_issues=initial_issues+issue_qty)
);
CREATE INDEX idx_ops_receipt_order ON ops_receipt(order_id, id);
