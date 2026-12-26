/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.workspace;

import cn.zhuatech.serviceagent.common.BusinessException;
import cn.zhuatech.serviceagent.model.*;
import cn.zhuatech.serviceagent.repository.OperatingUnitRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 严格以岗位和所属部门限定的执行队列；翻页不影响所有可见任务的统计。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
 * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
 */
@Service
public class WorkQueue {
  private final ExecutionScope scope;
  private final EntityManager em;
  private final JdbcTemplate db;
  private final OperatingUnitRepository units;
  private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
  private static final int PAGE = 25;
  private static final String JOIN =
      """
 FROM serviceagent_work_record w JOIN serviceagent_operating_unit u ON u.id=w.operating_unit_id
 WHERE u.active=TRUE
""";

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public WorkQueue(
      ExecutionScope scope, EntityManager em, JdbcTemplate db, OperatingUnitRepository units) {
    this.scope = scope;
    this.em = em;
    this.db = db;
    this.units = units;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public record Work(
      long id,
      String no,
      String code,
      String name,
      String unit,
      String unitCode,
      String team,
      long plan,
      long done,
      long issues,
      String state,
      String date,
      String version,
      int progress,
      boolean overdue) {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public record Plan(
      String record,
      String subject,
      String name,
      String unit,
      @tools.jackson.databind.annotation.JsonDeserialize(
              using = cn.zhuatech.serviceagent.workspace.StrictQuantity.class)
          int plan,
      LocalDate date,
      String version) {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public record Report(
      String step,
      @tools.jackson.databind.annotation.JsonDeserialize(
              using = cn.zhuatech.serviceagent.workspace.StrictQuantity.class)
          int good,
      @tools.jackson.databind.annotation.JsonDeserialize(
              using = cn.zhuatech.serviceagent.workspace.StrictQuantity.class)
          int issues,
      String note,
      String key,
      @tools.jackson.databind.annotation.JsonDeserialize(
              using = cn.zhuatech.serviceagent.workspace.StrictQuantity.class)
          Integer expectedDone,
      @tools.jackson.databind.annotation.JsonDeserialize(
              using = cn.zhuatech.serviceagent.workspace.StrictQuantity.class)
          Integer expectedIssues,
      String expectedState,
      @tools.jackson.databind.annotation.JsonDeserialize(using = StrictQuantity.class)
          Integer revision) {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private boolean canPlan(UserAccount a) {
    return a.getRole() == UserAccount.Role.ADMIN || a.getRole() == UserAccount.Role.DOMAIN_OPERATOR;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String scopeSql(UserAccount a, List<Object> args) {
    if (a.getOperatingUnitCode() == null) return JOIN;
    args.add(a.getOperatingUnitCode());
    return JOIN + " AND u.code=?";
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Work read(java.sql.ResultSet rs, LocalDate today) throws java.sql.SQLException {
    int done = rs.getInt("completed_qty"), plan = rs.getInt("planned_qty");
    var due = rs.getDate("due_date").toLocalDate();
    String state = rs.getString("status");
    return new Work(
        rs.getLong("id"),
        rs.getString("record_no"),
        rs.getString("subject_code"),
        rs.getString("subject_name"),
        rs.getString("unit_label"),
        rs.getString("unit_key"),
        rs.getString("workshop"),
        plan,
        done,
        rs.getLong("defect_qty"),
        state,
        due.toString(),
        rs.getString("version_no"),
        ProgressLedger.progress(done, plan),
        due.isBefore(today) && !state.equals("COMPLETED"));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String filter(
      List<Object> args,
      UserAccount actor,
      String state,
      String keyword,
      String unit,
      LocalDate from,
      LocalDate to,
      boolean late) {
    String where = scopeSql(actor, args);
    if (!unit.isEmpty()) {
      if (unit.length() > 32
          || actor.getOperatingUnitCode() != null && !unit.equals(actor.getOperatingUnitCode()))
        throw new ProgressLedger.Denied();
      where += " AND u.code=?";
      args.add(unit);
    }
    if (from != null && to != null && to.isBefore(from)) throw new BusinessException("起始日不得晚于截止日");
    if (from != null) {
      where += " AND w.due_date>=?";
      args.add(java.sql.Date.valueOf(from));
    }
    if (to != null) {
      where += " AND w.due_date<=?";
      args.add(java.sql.Date.valueOf(to));
    }
    if (late) {
      where += " AND w.status<>'COMPLETED' AND w.due_date<?";
      args.add(java.sql.Date.valueOf(LocalDate.now(ZONE)));
    }
    if (!"ALL".equals(state)) {
      if (!Set.of("RELEASED", "RUNNING", "PAUSED", "COMPLETED").contains(state))
        throw new BusinessException("不支持的任务状态");
      where += " AND w.status=?";
      args.add(state);
    }
    if (!keyword.isBlank()) {
      if (keyword.length() > 96 || keyword.chars().anyMatch(Character::isISOControl))
        throw new BusinessException("查询词不超过96字");
      String term =
          "%"
              + keyword
                  .strip()
                  .toLowerCase(Locale.ROOT)
                  .replace("!", "!!")
                  .replace("%", "!%")
                  .replace("_", "!_")
              + "%";
      where +=
          """
           AND (LOWER(w.record_no) LIKE ? ESCAPE '!' OR LOWER(w.subject_code) LIKE ? ESCAPE '!'
            OR LOWER(w.subject_name) LIKE ? ESCAPE '!')
          """;
      args.addAll(List.of(term, term, term));
    }
    return where;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Transactional(readOnly = true)
  public Map<String, Object> page(
      String state,
      String search,
      String unit,
      LocalDate from,
      LocalDate to,
      boolean late,
      int page) {
    if (page < 1 || page > 1000000) throw new BusinessException("页码超出范围");
    var user = scope.actor();
    var args = new ArrayList<Object>();
    var where = filter(args, user, state, search, unit, from, to, late);
    var today = LocalDate.now(ZONE);
    var stats =
        db.queryForMap(
            """
            SELECT COUNT(*) AS total,COALESCE(SUM(w.planned_qty),0) AS planned,
            COALESCE(SUM(w.completed_qty),0) AS done,COALESCE(SUM(w.defect_qty),0) AS issues,
            COUNT(CASE WHEN w.status='COMPLETED' THEN 1 END) AS finished,
            COUNT(CASE WHEN w.due_date<? AND w.status<>'COMPLETED' THEN 1 END) AS overdue
            """
                + where,
            withDate(today, args));
    args.add(PAGE);
    args.add((page - 1) * PAGE);
    var rows =
        db.query(
            "SELECT w.*,u.code AS unit_key,u.name AS unit_label,u.workshop"
                + where
                + " ORDER BY CASE WHEN w.status='COMPLETED' THEN 1 ELSE 0 END,w.due_date,w.id LIMIT"
                + " ? OFFSET ?",
            (rs, i) -> read(rs, today),
            args.toArray());
    var options =
        units.findAll().stream()
            .filter(u -> u.isActive() && scope.includes(user, u))
            .sorted(Comparator.comparing(OperatingUnit::getCode))
            .map(u -> Map.of("code", u.getCode(), "name", u.getName()))
            .toList();
    var normalized = new LinkedHashMap<String, Long>();
    stats.forEach((k, v) -> normalized.put(k.toLowerCase(Locale.ROOT), ((Number) v).longValue()));
    return Map.of(
        "items",
        rows,
        "stats",
        normalized,
        "units",
        options,
        "page",
        page,
        "size",
        PAGE,
        "user",
        user.getUsername(),
        "role",
        user.getRole().name(),
        "mayReport",
        ProgressLedger.canReport(user),
        "mayPlan",
        canPlan(user),
        "today",
        today.toString());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Object[] withDate(LocalDate day, List<Object> values) {
    List<Object> copy = new ArrayList<>();
    copy.add(java.sql.Date.valueOf(day));
    copy.addAll(values);
    return copy.toArray();
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Transactional(readOnly = true)
  public Map<String, Object> detail(long id, int page) {
    if (page < 1 || page > 1000000) throw new BusinessException("页码错误");
    var user = scope.actor();
    List<Object> args = new ArrayList<>();
    String where = scopeSql(user, args) + " AND w.id=?";
    args.add(id);
    LocalDate today = LocalDate.now(ZONE);
    var list =
        db.query(
            "SELECT w.*,u.code AS unit_key,u.name AS unit_label,u.workshop" + where,
            (rs, i) -> read(rs, today),
            args.toArray());
    if (list.isEmpty()) throw new ProgressLedger.Denied();
    var parts =
        db.query(
            """
            SELECT * FROM serviceagent_activity_record WHERE work_record_id=?
            ORDER BY reported_at DESC,id DESC LIMIT ? OFFSET ?
            """,
            (rs, i) -> {
              var row = new LinkedHashMap<String, Object>();
              row.put("id", rs.getLong("id"));
              row.put("step", rs.getString("operation_name"));
              row.put("done", rs.getInt("good_qty"));
              row.put("issues", rs.getInt("defect_qty"));
              row.put("who", rs.getString("operator_name"));
              row.put("time", rs.getTimestamp("reported_at").toLocalDateTime().toString());
              row.put("note", rs.getString("remark"));
              return row;
            },
            id,
            PAGE,
            (page - 1) * PAGE);
    long total =
        db.queryForObject(
            "SELECT COUNT(*) FROM serviceagent_activity_record WHERE work_record_id=?",
            Long.class,
            id);
    int revision = OrderIntervention.revision(db, id);
    return Map.of(
        "revision",
        revision,
        "changes",
        OrderIntervention.events(db, id, revision),
        "item",
        list.get(0),
        "exceptions",
        exceptions(user, list.get(0)),
        "events",
        parts,
        "page",
        page,
        "size",
        PAGE,
        "total",
        total,
        "mayReport",
        ProgressLedger.canReport(user),
        "mayPlan",
        canPlan(user));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Transactional(readOnly = true)
  public List<OrderIntervention.Item> earlier(long id, int before) {
    if (before < 1) throw new BusinessException("无效的变更序号");
    var actor = scope.actor();
    List<Object> args = new ArrayList<>();
    String where = scopeSql(actor, args) + " AND w.id=?";
    args.add(id);
    if (db.queryForObject("SELECT COUNT(*)" + where, Long.class, args.toArray()) != 1)
      throw new ProgressLedger.Denied();
    return OrderIntervention.events(db, id, before - 1);
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String text(String value, int limit, String label) {
    if (value == null
        || value.isBlank()
        || value.length() > limit
        || value.chars().anyMatch(Character::isISOControl))
      throw new BusinessException(label + "不能为空，最多 " + limit + " 个字符");
    return value.strip();
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Transactional
  public Long create(Plan p) {
    var user = scope.actor();
    if (!canPlan(user)) throw new ProgressLedger.Denied();
    if (p.plan() < 1
        || p.date() == null
        || p.date().isBefore(LocalDate.now(ZONE))
        || p.date().getYear() > 2200) throw new BusinessException("计划量须为正整数，截止日须为今天至2200年");
    var unit =
        units
            .findByCode(text(p.unit(), 32, "部门代码"))
            .filter(u -> u.getCode().equals(p.unit()) && scope.includes(user, u))
            .orElseThrow(ProgressLedger.Denied::new);
    var ref = text(p.record(), 32, "任务编号").toUpperCase(Locale.ROOT);
    if (!ref.matches("[A-Z0-9][A-Z0-9_.:-]{0,31}")) throw new BusinessException("请使用有效任务编号");
    var task =
        new WorkRecord(
            ref,
            text(p.subject(), 40, "业务代码"),
            text(p.name(), 120, "业务名称"),
            unit,
            p.plan(),
            0,
            0,
            p.date(),
            WorkRecord.Status.RELEASED,
            p.version() == null || p.version().isBlank() ? null : text(p.version(), 40, "业务版本"));
    try {
      em.persist(task);
      em.flush();
      return task.getId();
    } catch (PersistenceException e) {
      throw new ProgressLedger.Conflict("任务未创建，请核对业务编号及输入内容");
    }
  }

  /**
   * 按任务部门、原业务编号关联历史核算记录。不得扩展经办人的可见范围。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  private List<Map<String, Object>> exceptions(UserAccount actor, Work task) {
    String query =
        """
        SELECT c.case_id,c.business_date,c.state,c.severity,c.due_on,c.revision,c.owner_name
          FROM ops_case c
          JOIN serviceagent_operating_unit u ON u.code=c.unit_code
          JOIN serviceagent_work_record w ON w.operating_unit_id=u.id
         WHERE w.id=? AND LOWER(c.record_id)=? AND u.active=TRUE
        """;
    List<Object> args = new ArrayList<>();
    args.add(task.id());
    args.add(task.no().toLowerCase(Locale.ROOT));
    if (actor.getRole() == UserAccount.Role.DOMAIN_USER) {
      query += " AND c.opened_by=?";
      args.add(actor.getUsername());
    }
    if (actor.getOperatingUnitCode() != null) {
      query += " AND u.code=?";
      args.add(actor.getOperatingUnitCode());
    }
    return db.query(
        query
            + " ORDER BY CASE WHEN c.state='CLOSED' THEN 1 ELSE 0 END,c.business_date"
            + " DESC,c.case_id LIMIT 20",
        (rs, i) ->
            Map.<String, Object>of(
                "ref", rs.getString("case_id"),
                "asOf", rs.getDate("business_date").toLocalDate().toString(),
                "owner", rs.getString("owner_name"),
                "state", rs.getString("state"),
                "decision", rs.getString("severity"),
                "due", rs.getDate("due_on").toLocalDate().toString(),
                "revision", rs.getInt("revision")),
        args.toArray());
  }
}
