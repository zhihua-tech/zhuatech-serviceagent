/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.operations;

import cn.zhuatech.serviceagent.model.UserAccount;
import cn.zhuatech.serviceagent.repository.OperatingUnitRepository;
import cn.zhuatech.serviceagent.repository.UserRepository;
import java.time.*;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * 单条核算异常的跨角色处置与留痕；不修改业务主单。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
 * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
 */
@Service
public class ReviewDesk {
  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
  private static final int PAGE = 20;
  private final JdbcTemplate db;
  private final OperationsReviewService rules;
  private final UserRepository users;
  private final OperatingUnitRepository units;

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public ReviewDesk(
      JdbcTemplate db,
      OperationsReviewService rules,
      UserRepository users,
      OperatingUnitRepository units) {
    this.db = db;
    this.rules = rules;
    this.users = users;
    this.units = units;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  static final class Conflict extends RuntimeException {
    Conflict(String message) {
      super(message);
    }
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  static final class Denied extends RuntimeException {}

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  record Actor(String name, String role, String unit) {
    boolean global() {
      return unit == null && !role.equals("DOMAIN_USER");
    }

    boolean reviewer() {
      return role.equals("QUALITY") || role.equals("ADMIN");
    }

    boolean operator() {
      return role.equals("DOMAIN_OPERATOR") || role.equals("ADMIN");
    }

    boolean visible(Ticket t) {
      return (global() || t.unit().equals(unit))
          && (!role.equals("DOMAIN_USER") || t.creator().equals(name));
    }
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  record Ticket(
      String id,
      String unit,
      String record,
      String asOf,
      String state,
      String severity,
      String creator,
      String owner,
      String due,
      int revision,
      long created,
      long updated) {}

  /**
   * 始终重读账号，拒绝停用账号与未绑定部门的普通账号。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  private Actor actor(String name) {
    UserAccount u =
        users.findByUsername(name).filter(UserAccount::isEnabled).orElseThrow(Denied::new);
    var a = new Actor(u.getUsername(), u.getRole().name(), u.getOperatingUnitCode());
    if (!a.global() && (a.unit() == null || !active(a.unit()))) throw new Denied();
    return a;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private boolean active(String code) {
    return units
        .findByCode(code)
        .filter(unit -> unit.isActive() && unit.getCode().equals(code))
        .isPresent();
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Ticket read(java.sql.ResultSet rs, int index) throws java.sql.SQLException {
    return new Ticket(
        rs.getString("case_id"),
        rs.getString("unit_code"),
        rs.getString("record_id"),
        rs.getDate("business_date").toLocalDate().toString(),
        rs.getString("state"),
        rs.getString("severity"),
        rs.getString("opened_by"),
        rs.getString("owner_name"),
        rs.getDate("due_on").toLocalDate().toString(),
        rs.getInt("revision"),
        rs.getLong("created_ms"),
        rs.getLong("updated_ms"));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Ticket ticket(Actor a, String id) {
    if (!id.matches("[a-f0-9-]{36}")) throw new IllegalArgumentException("编号格式错误");
    var found = db.query("SELECT * FROM ops_case WHERE case_id=?", this::read, id);
    if (found.isEmpty() || !a.visible(found.get(0))) throw new Denied();
    return found.get(0);
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private List<String> actions(Actor a, Ticket t) {
    if ("CLOSED".equals(t.state())) return List.of();
    if ("PENDING".equals(t.state())) {
      return a.reviewer() && !a.name().equals(t.creator()) && !a.name().equals(t.owner())
          ? List.of("CLOSE", "RETURN")
          : List.of();
    }
    if (a.name().equals(t.owner()) && !a.role().equals("QUALITY")) return List.of("SUBMIT");
    return a.operator() ? List.of("CLAIM") : List.of();
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> summary(Actor a, Ticket t, String today) {
    return Map.of(
        "ticket",
        t,
        "actions",
        actions(a, t),
        "overdue",
        !t.state().equals("CLOSED") && t.due().compareTo(today) < 0);
  }

  /**
   * 在 SQL 层隔离数据。队列按截止日、创建时间、编号稳定排序。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  @Transactional(readOnly = true)
  public Map<String, Object> list(
      String name, String state, String focus, String search, int page, String band) {
    Actor a = actor(name);
    LocalDate now = LocalDate.now(ZONE);
    String today = now.toString();
    if (page < 1
        || page > 100000
        || !Set.of("ALL", "OPEN", "RETURNED", "PENDING", "CLOSED").contains(state))
      throw new IllegalArgumentException("分页或状态无效");
    List<Object> args = new ArrayList<>();
    String scope = " FROM ops_case WHERE 1=1";
    if (!a.global()) {
      scope += " AND unit_code=?";
      args.add(a.unit());
    }
    if (a.role().equals("DOMAIN_USER")) {
      scope += " AND opened_by=?";
      args.add(a.name());
    }
    if (!search.isBlank()) {
      String q = OpsInput.id(search);
      scope += " AND record_key LIKE ? ESCAPE '!'";
      args.add(q.toLowerCase(Locale.ROOT).replace("_", "!_") + "%");
    }
    if (!state.equals("ALL")) {
      scope += " AND state=?";
      args.add(state);
    }
    switch (focus) {
      case "ALL" -> {}
      case "MINE" -> {
        scope += " AND owner_name=? AND state IN ('OPEN','RETURNED')";
        args.add(a.name());
      }
      case "REVIEW" -> {
        if (!a.reviewer()) throw new Denied();
        scope += " AND state='PENDING' AND opened_by<>? AND owner_name<>?";
        args.add(a.name());
        args.add(a.name());
      }
      case "LATE" -> {
        scope += " AND state<>'CLOSED' AND due_on<?";
        args.add(java.sql.Date.valueOf(today));
      }
      default -> throw new IllegalArgumentException("筛选条件不正确");
    }
    LocalDate businessDay = now;
    java.sql.Date day = java.sql.Date.valueOf(businessDay);
    java.sql.Date limit = java.sql.Date.valueOf(businessDay.plusDays(3));
    // 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
    // 截止日只决定未办结项的区间，办结后仍保留业务原始截止日。
    String bandSql =
        """
        CASE WHEN state='CLOSED' THEN 'ARCHIVED'
             WHEN due_on < ? THEN 'OVERDUE'
             WHEN due_on = ? THEN 'TODAY'
             WHEN due_on <= ? THEN 'NEXT3'
             ELSE 'LATER' END
        """;
    List<Object> all = new ArrayList<>(List.of(day, day, limit));
    all.addAll(args);
    Map<String, Long> buckets = new LinkedHashMap<>();
    for (String nameOfBucket : List.of("OVERDUE", "TODAY", "NEXT3", "LATER", "ARCHIVED"))
      buckets.put(nameOfBucket, 0L);
    db.query(
        "SELECT deadline_band,COUNT(*) AS hits FROM (SELECT "
            + bandSql
            + " AS deadline_band"
            + scope
            + ") scoped_cases GROUP BY deadline_band",
        (org.springframework.jdbc.core.RowCallbackHandler)
            rs -> buckets.put(rs.getString(1), rs.getLong(2)),
        all.toArray());
    long matches = buckets.values().stream().mapToLong(Long::longValue).sum();
    if (!band.equals("ALL")) {
      if (!buckets.containsKey(band)) throw new IllegalArgumentException("截止范围无效");
      scope += " AND (" + bandSql + ")=?";
      args.addAll(List.of(day, day, limit, band));
    }
    long total = band.equals("ALL") ? matches : buckets.get(band);

    args.add(PAGE);
    args.add((page - 1) * PAGE);
    var items =
        db
            .query(
                "SELECT *" + scope + " ORDER BY due_on, created_ms, case_id LIMIT ? OFFSET ?",
                this::read,
                args.toArray())
            .stream()
            .map(t -> summary(a, t, today))
            .toList();
    var available =
        units.findAll().stream()
            .filter(u -> u.isActive() && (a.global() || u.getCode().equals(a.unit())))
            .map(u -> Map.of("code", u.getCode(), "name", u.getName()))
            .toList();
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("user", a.name());
    result.put("role", a.role());
    result.put("units", available);
    result.put("rows", items);
    result.put("total", total);
    result.put("bands", buckets);
    result.put("matched", matches);
    result.put("today", today);
    result.put("size", PAGE);
    result.put("fixed", ReviewPolicy.FIXED);
    result.put("proof", ReviewPolicy.PROOF);
    result.put("canOpen", !a.role().equals("QUALITY"));
    return result;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Transactional(readOnly = true)
  public Map<String, Object> detail(String name, String id) {
    Actor a = actor(name);
    Ticket t = ticket(a, id);
    var out = new LinkedHashMap<>(summary(a, t, LocalDate.now(ZONE).toString()));
    var events =
        db.query(
            """
            SELECT * FROM ops_case_event WHERE case_id=? AND revision<=? ORDER BY revision
            """,
            (rs, i) -> {
              Map<String, Object> event = new LinkedHashMap<>();
              for (String col :
                  List.of("actor_name", "action_code", "from_state", "to_state", "action_note"))
                event.put(col, rs.getString(col));
              event.put("revision", rs.getInt("revision"));
              event.put("time", rs.getLong("action_ms"));
              if (rs.getString("evidence") != null)
                event.put("evidence", decode(rs.getString("evidence")));
              return event;
            },
            id,
            t.revision());
    out.put("events", events);
    return out;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @SuppressWarnings("unchecked")
  private Map<String, Object> decode(String snapshot) {
    return JSON.readValue(snapshot, Map.class);
  }

  /**
   * 不接受客户端传入的状态、建议或指标。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  @SuppressWarnings("unchecked")
  private Map<String, Object> evidence(String date, Object row) {
    if (!(row instanceof Map<?, ?>)) throw new IllegalArgumentException("需要一条完整的核算记录");
    var result = rules.execute(Map.of("asOf", date, "records", List.of(row)));
    var first = ((List<Map<String, Object>>) result.get("results")).get(0);
    return Map.of(
        "input",
        OpsInput.safe(row),
        "output",
        OpsInput.safe(first),
        "decision",
        first.get("decision"),
        "asOf",
        date,
        "rule",
        rules.schema().get("version"));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private void log(
      String id,
      int version,
      String action,
      String actor,
      String before,
      String after,
      String note,
      long now,
      Map<String, Object> proof) {
    db.update(
        """
INSERT INTO ops_case_event
(case_id,revision,action_code,actor_name,from_state,to_state,action_note,action_ms,evidence)
VALUES (?,?,?,?,?,?,?,?,?)
""",
        id,
        version,
        action,
        actor,
        before,
        after,
        note,
        now,
        proof == null ? null : JSON.writeValueAsString(proof));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String note(Object value) {
    String s = OpsInput.text(value);
    if (s.length() < 4 || s.codePoints().noneMatch(Character::isLetterOrDigit))
      throw new IllegalArgumentException("请填写至少四个字符的处置依据");
    return s;
  }

  /**
   * 业务唯一键抑制网络重试和多窗口重复建单。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  @Transactional
  public String create(String name, Map<String, Object> data) {
    Actor a = actor(name);
    if (a.role().equals("QUALITY")) throw new Denied();
    OpsInput.keys(data, List.of("unit", "asOf", "row", "note"));
    String code = OpsInput.text(data.get("unit"));
    if ((!a.global() && !code.equals(a.unit())) || !active(code)) throw new Denied();
    String reason = note(data.get("note"));
    String day = OpsInput.date(data.get("asOf")).toString();
    var original = evidence(day, data.get("row"));
    String severity = original.get("decision").toString();
    if ("PASS".equals(severity)) throw new IllegalArgumentException("条件已满足，无需发起异常处置");
    String record = OpsInput.id(((Map<?, ?>) data.get("row")).get("id"));
    String id = UUID.randomUUID().toString();
    long now = System.currentTimeMillis();
    var due =
        LocalDate.now(ZONE)
            .plusDays(severity.equals("HOLD") ? ReviewPolicy.URGENT : ReviewPolicy.REGULAR);
    try {
      db.update(
          """
INSERT INTO ops_case
(case_id,unit_code,record_id,record_key,business_date,state,severity,opened_by,owner_name,due_on,revision,created_ms,updated_ms)
VALUES (?,?,?,?,?,'OPEN',?,?,?,?,0,?,?)
""",
          id,
          code,
          record,
          record.toLowerCase(Locale.ROOT),
          java.sql.Date.valueOf(day),
          severity,
          a.name(),
          a.name(),
          java.sql.Date.valueOf(due),
          now,
          now);
    } catch (DuplicateKeyException e) {
      throw new Conflict("本部门该日期及编号已登记，请在处置台账查询");
    }
    log(id, 0, "OPEN", a.name(), "", "OPEN", reason, now, original);
    return id;
  }

  /**
   * 版本号条件更新，事件和主记录在同一事务提交。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  @Transactional
  @SuppressWarnings("unchecked")
  public String change(String name, String id, Map<String, Object> data) {
    Actor a = actor(name);
    Ticket t = ticket(a, id);
    String action = OpsInput.text(data.get("action"));
    OpsInput.keys(
        data,
        "SUBMIT".equals(action)
            ? List.of("version", "action", "note", "row")
            : List.of("version", "action", "note"));
    if (!(data.get("version") instanceof Integer version) || version < 0)
      throw new IllegalArgumentException("需要非负整数版本号");
    if (t.revision() != version) throw new Conflict("记录已变更，请刷新查看最新进度");
    if (!actions(a, t).contains(action)) throw new Denied();
    String reason = note(data.get("note")), owner = t.owner();
    String next;
    Map<String, Object> proof = null;
    switch (action) {
      case "CLAIM" -> {
        next = t.state();
        owner = a.name();
      }
      case "SUBMIT" -> {
        var original =
            decode(
                db.queryForObject(
                    "SELECT evidence FROM ops_case_event WHERE case_id=? AND revision=0",
                    String.class,
                    id));
        proof = evidence(t.asOf(), data.get("row"));
        var after = (Map<String, Object>) proof.get("input");
        if (!t.record().equals(OpsInput.id(after.get("id"))))
          throw new IllegalArgumentException("不能更换业务编号");
        ReviewPolicy.compare((Map<String, Object>) original.get("input"), after);
        if (!"PASS".equals(proof.get("decision")))
          throw new IllegalArgumentException("重新核算仍未满足条件，请核对修正值");
        next = "PENDING";
      }
      case "RETURN" -> next = "RETURNED";
      case "CLOSE" -> next = "CLOSED";
      default -> throw new IllegalArgumentException("操作无效");
    }
    long now = System.currentTimeMillis();
    int updated =
        db.update(
            """
            UPDATE ops_case SET state=?,owner_name=?,revision=revision+1,updated_ms=?
            WHERE case_id=? AND revision=? AND state=?
            """,
            next,
            owner,
            now,
            id,
            version,
            t.state());
    if (updated != 1) throw new Conflict("另一位同事已处理，请刷新后核对");
    log(id, version + 1, action, a.name(), t.state(), next, reason, now, proof);
    return id;
  }

  /**
   * 同批同日期、同部门；由服务重算每条证据。任何错误都撤销本次新增及初始日志。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  @Transactional
  public List<Map<String, String>> createBatch(String user, Map<String, Object> input) {
    if (actor(user).role().equals("QUALITY")) throw new Denied();
    OpsInput.keys(input, List.of("unit", "asOf", "records", "note"));
    if (!(input.get("records") instanceof List<?> records)
        || records.isEmpty()
        || records.size() > 20) throw new IllegalArgumentException("请选择 1 至 20 条异常记录");
    var seen = new HashSet<String>();
    var output = new ArrayList<Map<String, String>>();
    for (int i = 0; i < records.size(); i++) {
      Object value = records.get(i);
      String line = "第 " + (i + 1) + " 条：";
      if (!(value instanceof Map<?, ?> item))
        throw new IllegalArgumentException(line + "业务记录必须是对象");
      try {
        String ref = OpsInput.id(item.get("id"));
        if (!seen.add(ref.toLowerCase(Locale.ROOT)))
          throw new IllegalArgumentException("批内编号重复：" + ref);
        var request = new LinkedHashMap<>(input);
        request.remove("records");
        request.put("row", item);
        String id = create(user, request);
        output.add(Map.of("id", id, "record", ref));
      } catch (Conflict e) {
        throw new Conflict(line + e.getMessage() + "；整批未登记");
      } catch (IllegalArgumentException e) {
        throw new IllegalArgumentException(line + e.getMessage() + "；整批未登记");
      }
    }
    return List.copyOf(output);
  }
}
