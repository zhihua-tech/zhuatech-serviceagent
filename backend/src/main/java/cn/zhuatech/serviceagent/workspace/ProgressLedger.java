/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.workspace;

import cn.zhuatech.serviceagent.common.BusinessException;
import cn.zhuatech.serviceagent.model.*;
import cn.zhuatech.serviceagent.repository.ActivityRecordRepository;
import jakarta.persistence.*;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 按用户和请求号保存回执；锁定任务后再次核对数据范围和剩余额度。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
 * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
 */
@Service
public class ProgressLedger {
  private final ExecutionScope scope;
  private final EntityManager entityManager;
  private final ActivityRecordRepository activities;
  private final JdbcTemplate db;

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public ProgressLedger(
      ExecutionScope scope,
      EntityManager entityManager,
      ActivityRecordRepository activities,
      JdbcTemplate db) {
    this.scope = scope;
    this.entityManager = entityManager;
    this.activities = activities;
    this.db = db;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public record Quantity(int done, int issues, String state, Integer revision) {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public record Receipt(
      String key,
      String record,
      String stage,
      int done,
      int issues,
      int progress,
      String state,
      boolean replayed,
      long timestamp) {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @org.springframework.web.bind.annotation.ResponseStatus(
      org.springframework.http.HttpStatus.CONFLICT)
  public static final class Conflict extends RuntimeException {
    Conflict(String message) {
      super(message);
    }
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @org.springframework.web.bind.annotation.ResponseStatus(
      org.springframework.http.HttpStatus.FORBIDDEN)
  public static final class Denied extends RuntimeException {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public static boolean canReport(UserAccount actor) {
    return actor.getRole() == UserAccount.Role.DOMAIN_USER
        || actor.getRole() == UserAccount.Role.ADMIN;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private TicketKey check(String stage, int done, int issues, String note) {
    if (done < 1
        || issues < 0
        || stage == null
        || stage.isBlank()
        || stage.length() > 50
        || stage.chars().anyMatch(Character::isISOControl)
        || note != null
            && (note.length() > 200
                || note.codePoints()
                    .anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\r')))
      throw new BusinessException("填写处理步骤、正整数完成量与非负整数异常量，备注最多 200 字");
    return new TicketKey(
        stage.strip(), done, issues, note == null || note.isBlank() ? null : note.strip());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  record TicketKey(String step, int good, int bad, String remark) {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public static int progress(int done, int plan) {
    return plan <= 0 ? 0 : Math.min(100, Math.max(0, (int) Math.round(100.0 * done / plan)));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Receipt prior(
      UserAccount actor, WorkRecord task, String key, TicketKey input, Quantity initial) {
    var found =
        db.query(
            """
            SELECT * FROM ops_receipt WHERE actor_id=? AND submission_key=?
            """,
            (rs, i) -> {
              var previous =
                  new TicketKey(
                      rs.getString("stage_label"),
                      rs.getInt("valid_qty"),
                      rs.getInt("issue_qty"),
                      rs.getString("explanation"));
              if (rs.getLong("order_id") != task.getId().longValue()
                  || !previous.equals(input)
                  || initial != null
                      && (initial.done() != rs.getInt("initial_done")
                          || initial.issues() != rs.getInt("initial_issues")
                          || !Objects.equals(initial.state(), rs.getString("initial_status"))))
                throw new Conflict("同一提交号已用于其他内容，请核对原回执");
              int done = rs.getInt("final_done");
              return new Receipt(
                  key,
                  task.getRecordNo(),
                  input.step(),
                  done,
                  rs.getInt("final_issues"),
                  progress(
                      done,
                      rs.getObject("reported_plan") == null
                          ? task.getPlannedQty()
                          : rs.getInt("reported_plan")),
                  rs.getString("final_status"),
                  true,
                  rs.getLong("recorded_ms"));
            },
            actor.getId(),
            key);
    return found.isEmpty() ? null : found.get(0);
  }

  /**
   * 写入和回执同事务，旧接口不伪造可重放的业务提交号。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
  public Receipt record(
      Long id, String operation, int done, int issues, String note, String key, Quantity expected) {
    var actor = scope.actor();
    if (!canReport(actor)) throw new Denied();
    var value = check(operation, done, issues, note);
    if (key != null && !key.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}"))
      throw new BusinessException("请使用规范的提交编号");
    if (id == null || id < 1) throw new BusinessException("请选择有效任务");
    var task = entityManager.find(WorkRecord.class, id, LockModeType.PESSIMISTIC_WRITE);
    if (task == null || !scope.includes(actor, task.getOperatingUnit())) throw new Denied();
    if (key != null) {
      var repeat = prior(actor, task, key, value, expected);
      if (repeat != null) return repeat;
    }
    int previous = task.getCompletedQty(), previousIssues = task.getDefectQty();
    if (expected != null
        && !Objects.equals(
            expected.revision() == null ? 0 : expected.revision(),
            OrderIntervention.revision(db, id))) throw new Conflict("任务已调整，请重新核对计划后提交");
    if (expected != null
        && (expected.done() != previous
            || expected.issues() != previousIssues
            || !task.getStatus().name().equals(expected.state())))
      throw new Conflict("任务进度已变化，请刷新后按最新剩余量确认");
    if (task.getStatus() != WorkRecord.Status.RELEASED
        && task.getStatus() != WorkRecord.Status.RUNNING)
      throw new BusinessException("已暂停或已完成的任务不可继续提交");
    if (previous < 0
        || previousIssues < 0
        || (long) previous + done > task.getPlannedQty()
        || (long) previousIssues + issues > Integer.MAX_VALUE)
      throw new BusinessException("完成量超过剩余计划，或异常累计超出可登记范围");
    var started = task.getStatus().name();
    task.report(done, issues);
    activities.saveAndFlush(
        new ActivityRecord(task, value.step(), done, issues, actor.getFullName(), value.remark()));
    long now = System.currentTimeMillis();
    String reference = key == null ? UUID.randomUUID().toString() : key;
    try {
      db.update(
          """
INSERT INTO ops_receipt
(actor_id,submission_key,order_id,stage_label,valid_qty,issue_qty,explanation,initial_done,
initial_issues,initial_status,final_done,final_issues,final_status,recorded_ms,reported_plan)
VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
""",
          actor.getId(),
          reference,
          id,
          value.step(),
          done,
          issues,
          value.remark(),
          previous,
          previousIssues,
          started,
          task.getCompletedQty(),
          task.getDefectQty(),
          task.getStatus().name(),
          now,
          task.getPlannedQty());
    } catch (DuplicateKeyException collision) {
      throw new Conflict("提交号重复，请刷新任务并核对历史记录");
    }
    return new Receipt(
        reference,
        task.getRecordNo(),
        value.step(),
        task.getCompletedQty(),
        task.getDefectQty(),
        progress(task.getCompletedQty(), task.getPlannedQty()),
        task.getStatus().name(),
        false,
        now);
  }
}
