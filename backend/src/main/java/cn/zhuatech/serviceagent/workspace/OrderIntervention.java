/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.workspace;

import cn.zhuatech.serviceagent.common.BusinessException;
import cn.zhuatech.serviceagent.model.UserAccount;
import java.sql.Date;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 下达后暂停、恢复和计划更正。以工单行锁串行化主管与执行人提交。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
 * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
 */
@Service
public class OrderIntervention {
  private final ExecutionScope scope;
  private final JdbcTemplate db;
  private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public OrderIntervention(ExecutionScope scope, JdbcTemplate db) {
    this.scope = scope;
    this.db = db;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public record Change(
      String action,
      @tools.jackson.databind.annotation.JsonDeserialize(using = StrictQuantity.class)
          Integer revision,
      @tools.jackson.databind.annotation.JsonDeserialize(using = StrictQuantity.class)
          Integer expectedDone,
      @tools.jackson.databind.annotation.JsonDeserialize(using = StrictQuantity.class)
          Integer expectedIssues,
      String expectedState,
      @tools.jackson.databind.annotation.JsonDeserialize(using = StrictQuantity.class) Integer plan,
      LocalDate date,
      String note) {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public record Item(
      int revision,
      String action,
      String before,
      String after,
      int oldPlan,
      int newPlan,
      String oldDue,
      String newDue,
      String actor,
      String note,
      long at) {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  record Current(long unitId, int planned, int finished, int issues, LocalDate due, String state) {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public static boolean mayPlan(UserAccount who) {
    return who.getRole() == UserAccount.Role.ADMIN
        || who.getRole() == UserAccount.Role.DOMAIN_OPERATOR;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Current getLocked(UserAccount user, long id) {
    var locks =
        db.query(
            """
SELECT w.operating_unit_id,w.planned_qty,w.completed_qty,w.defect_qty,w.due_date,w.status,u.code
  FROM serviceagent_work_record w
  JOIN serviceagent_operating_unit u ON u.id=w.operating_unit_id
 WHERE w.id=? AND u.active=TRUE FOR UPDATE
""",
            (rs, index) -> {
              String code = user.getOperatingUnitCode();
              if (code != null && !code.equals(rs.getString("code")))
                throw new ProgressLedger.Denied();
              return new Current(
                  rs.getLong("operating_unit_id"),
                  rs.getInt("planned_qty"),
                  rs.getInt("completed_qty"),
                  rs.getInt("defect_qty"),
                  rs.getDate("due_date").toLocalDate(),
                  rs.getString("status"));
            },
            id);
    if (locks.isEmpty()) throw new ProgressLedger.Denied();
    return locks.get(0);
  }

  /**
   * 只接受当前界面看到的版本；重复写不会自动切换为相反操作。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
  public Map<String, Object> execute(long id, Change c) {
    var actor = scope.actor();
    if (!mayPlan(actor)) throw new ProgressLedger.Denied();
    if (c == null
        || c.action() == null
        || c.revision() == null
        || c.expectedDone() == null
        || c.expectedIssues() == null
        || c.expectedState() == null
        || c.revision() < 0) throw new BusinessException("请先重新打开任务，核对状态与进度");
    if (c.note() == null
        || c.note().strip().length() < 4
        || c.note().length() > 200
        || c.note().chars().anyMatch(Character::isISOControl)
        || c.note().codePoints().noneMatch(Character::isLetterOrDigit))
      throw new BusinessException("请填写4–200个字符的单行变更原因");
    var now = getLocked(actor, id);
    int last = revision(db, id);
    if (last != c.revision()
        || c.expectedDone() != now.finished()
        || c.expectedIssues() != now.issues()
        || !now.state().equals(c.expectedState())) {
      throw new ProgressLedger.Conflict("该任务的进度或计划已变化，请刷新后核对");
    }
    if ("COMPLETED".equals(now.state())) throw new BusinessException("办结记录不能更改");
    int plan = now.planned();
    LocalDate due = now.due();
    String after = now.state();
    switch (c.action()) {
      case "PAUSE" -> {
        requireNoPlan(c);
        if (!Set.of("RELEASED", "RUNNING").contains(after))
          throw new BusinessException("只有执行中的任务可暂停");
        after = "PAUSED";
      }
      case "RESUME" -> {
        requireNoPlan(c);
        if (!after.equals("PAUSED")) throw new BusinessException("仅可恢复已暂停任务");
        after = now.finished() > 0 ? "RUNNING" : "RELEASED";
      }
      case "REPLAN" -> {
        if (!after.equals("PAUSED")) throw new BusinessException("变更计划前须先暂停，核对后再恢复");
        if (c.plan() == null || c.plan() < 1 || c.plan() <= now.finished())
          throw new BusinessException("新计划须超过当前完成量，不能通过变更计划强制办结");
        if (c.date() == null || c.date().isBefore(LocalDate.now(ZONE)) || c.date().getYear() > 2200)
          throw new BusinessException("请设置有效的截止日");
        if (c.date().equals(due) && c.plan() == plan) throw new BusinessException("计划和日期均未变化");
        plan = c.plan();
        due = c.date();
      }
      default -> throw new BusinessException("无效的计划动作");
    }
    long at = System.currentTimeMillis();
    db.update(
        """
UPDATE serviceagent_work_record SET status=?,planned_qty=?,due_date=?,updated_at=CURRENT_TIMESTAMP(6)
 WHERE id=?
""",
        after,
        plan,
        Date.valueOf(due),
        id);
    int revision = Math.addExact(last, 1);
    db.update(
        """
INSERT INTO ops_intervention(order_id,revision,event_kind,old_status,new_status,old_unit_id,next_unit_id,
    old_due,next_due,old_plan,next_plan,note,operator_id,changed_ms) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)
""",
        id,
        revision,
        c.action(),
        now.state(),
        after,
        now.unitId(),
        now.unitId(),
        Date.valueOf(now.due()),
        Date.valueOf(due),
        now.planned(),
        plan,
        c.note().strip(),
        actor.getId(),
        at);
    return Map.of(
        "revision", revision, "state", after, "plan", plan, "date", due.toString(), "time", at);
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private void requireNoPlan(Change c) {
    if (c.date() != null || c.plan() != null) throw new BusinessException("暂停或恢复时不能修改数量和日期");
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  static int revision(JdbcTemplate db, long id) {
    return db.queryForObject(
        "SELECT COALESCE(MAX(revision),0) FROM ops_intervention WHERE order_id=?",
        Integer.class,
        id);
  }

  /**
   * 调用方已检查任务可见性。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  static List<Item> events(JdbcTemplate db, long id, int revision) {
    return db.query(
        """
SELECT e.*,a.username FROM ops_intervention e JOIN serviceagent_user a ON a.id=e.operator_id
WHERE e.order_id=? AND e.revision<=? ORDER BY e.revision DESC LIMIT 20
""",
        (rs, i) ->
            new Item(
                rs.getInt("revision"),
                rs.getString("event_kind"),
                rs.getString("old_status"),
                rs.getString("new_status"),
                rs.getInt("old_plan"),
                rs.getInt("next_plan"),
                rs.getDate("old_due").toLocalDate().toString(),
                rs.getDate("next_due").toLocalDate().toString(),
                rs.getString("username"),
                rs.getString("note"),
                rs.getLong("changed_ms")),
        id,
        revision);
  }
}
