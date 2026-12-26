/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.workspace;

import static org.junit.jupiter.api.Assertions.*;

import cn.zhuatech.serviceagent.security.JwtService;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 直接验证接口与提交后的数据库，不复用浏览器计算。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
 * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties =
        "spring.datasource.url=${SPRING_DATASOURCE_URL:jdbc:h2:mem:serviceagent_execution;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}")
class ExecutionHttpTest {
  @LocalServerPort int port;
  @Autowired JwtService jwt;
  @Autowired JdbcTemplate db;
  private final HttpClient client = HttpClient.newHttpClient();
  private final JsonMapper json = JsonMapper.builder().build();
  private final String root = "/api/execution/orders";

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String unit() {
    return db.queryForObject(
        "SELECT operating_unit_code FROM serviceagent_user WHERE username='operator'",
        String.class);
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String ref() {
    return "J" + UUID.randomUUID().toString().substring(0, 16);
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> plan(String unit, String no, int planned) {
    return Map.of(
        "record",
        no,
        "subject",
        "Q4",
        "name",
        "核验真实业务提交",
        "unit",
        unit,
        "plan",
        planned,
        "date",
        LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(8).toString(),
        "version",
        "R1");
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> report(int qty, String key) {
    return Map.of(
        "key",
        key,
        "step",
        "第一轮复核",
        "good",
        qty,
        "issues",
        1,
        "note",
        "现场登记结果",
        "expectedDone",
        0,
        "expectedIssues",
        0,
        "expectedState",
        "RELEASED");
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private HttpResponse<String> call(String login, String path, Object data) throws Exception {
    var req =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(20));
    if (login != null) req.header("Authorization", "Bearer " + jwt.generate(login));
    if (data != null)
      req.header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(data)));
    return client.send(req.build(), HttpResponse.BodyHandlers.ofString());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private JsonNode expect(int status, String user, String path, Object body) throws Exception {
    var resp = call(user, path, body);
    assertEquals(status, resp.statusCode(), resp.body());
    return json.readTree(resp.body()).path("data");
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private long create(String unit, String no, int plan) throws Exception {
    return expect(200, "planner", root, plan(unit, no, plan)).path("id").asLong();
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void realHistoryAndScopedTotals() throws Exception {
    String ref = ref();
    long id = create(unit(), ref, 8);
    expect(409, "planner", root, plan(unit(), ref, 8));
    expect(403, "operator", root, plan(unit(), ref(), 8));
    expect(403, "quality", root, plan(unit(), ref(), 8));
    expect(401, null, root, null);
    expect(400, "admin", root + "?page=0", null);
    expect(400, "admin", root + "?from=2027-12-15&to=2027-12-01", null);
    String key = UUID.randomUUID().toString(), path = root + "/" + id + "/reports";
    expect(403, "quality", path, report(1, key));
    expect(403, "planner", path, report(1, key));
    expect(400, "operator", path, report(9, key));
    var hit = expect(200, "operator", path, report(6, key));
    assertEquals(6, hit.path("done").asInt());
    assertFalse(hit.path("replayed").asBoolean());
    assertTrue(expect(200, "operator", path, report(6, key)).path("replayed").asBoolean());
    var wrongBase = new LinkedHashMap<>(report(6, key));
    wrongBase.put("expectedState", "PAUSED");
    expect(409, "operator", path, wrongBase);
    expect(409, "operator", path, report(2, key));
    expect(409, "operator", path, report(2, UUID.randomUUID().toString()));
    var list = expect(200, "operator", root + "?q=" + ref + "&state=RUNNING", null);
    assertEquals(1, list.path("stats").path("total").asInt());
    assertEquals(8, list.path("stats").path("planned").asInt());
    assertEquals(6, list.path("stats").path("done").asInt());
    assertEquals(75, list.path("items").get(0).path("progress").asInt());
    assertEquals(1, expect(200, "quality", root + "/" + id, null).path("events").size());
    assertEquals(
        1,
        db.queryForObject("SELECT COUNT(*) FROM ops_receipt WHERE order_id=?", Integer.class, id));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void oldAndNewEndpointsRespectTeamBoundary() throws Exception {
    String other =
        db.queryForObject(
            "SELECT code FROM serviceagent_operating_unit WHERE code<>? AND active=true ORDER BY"
                + " code LIMIT 1",
            String.class,
            unit());
    String record = ref();
    long id = create(other, record, 12);
    expect(403, "operator", root + "/" + id, null);
    expect(403, "operator", root + "/" + id + "/reports", report(2, UUID.randomUUID().toString()));
    assertEquals(
        0,
        expect(200, "operator", root + "?q=" + record, null).path("stats").path("total").asInt());
    var old = Map.of("operationName", "历史接口验证", "goodQty", 1, "defectQty", 0, "remark", "仅测试库");
    var response = call("operator", "/api/shopfloor/work-orders/" + id + "/reports", old);
    assertEquals(403, response.statusCode(), response.body());
    assertFalse(call("operator", "/api/shopfloor/dashboard", null).body().contains(record));
    assertEquals(
        0,
        db.queryForObject(
            "SELECT completed_qty FROM serviceagent_work_record WHERE id=?", Integer.class, id));
    assertEquals(
        0,
        db.queryForObject(
            "SELECT COUNT(*) FROM serviceagent_activity_record WHERE work_record_id=?",
            Integer.class,
            id));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private List<Integer> race(String path, String left, String right) throws Exception {
    var go = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var a =
          pool.submit(
              () -> {
                go.await();
                return call("operator", path, report(4, left)).statusCode();
              });
      var b =
          pool.submit(
              () -> {
                go.await();
                return call("operator", path, report(4, right)).statusCode();
              });
      go.countDown();
      return java.util.stream.Stream.of(a.get(), b.get()).sorted().toList();
    }
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void sameSubmissionIsSafeAndSeparateRequestsConflict() throws Exception {
    String key = UUID.randomUUID().toString();
    long id = create(unit(), ref(), 4);
    assertEquals(List.of(200, 200), race(root + "/" + id + "/reports", key, key));
    long other = create(unit(), ref(), 4);
    assertEquals(
        List.of(200, 409),
        race(
            root + "/" + other + "/reports",
            UUID.randomUUID().toString(),
            UUID.randomUUID().toString()));
    for (long task : List.of(id, other)) {
      assertEquals(
          1,
          db.queryForObject(
              "SELECT COUNT(*) FROM ops_receipt WHERE order_id=?", Integer.class, task));
      assertEquals(
          1,
          db.queryForObject(
              "SELECT COUNT(*) FROM serviceagent_activity_record WHERE work_record_id=?",
              Integer.class,
              task));
      var row = expect(200, "operator", root + "/" + task, null).path("item");
      assertEquals(4, row.path("done").asInt());
      assertEquals(1, row.path("issues").asInt());
      assertEquals("COMPLETED", row.path("state").asString());
    }
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void compatibilityPathRemainsUsableAndPausedOrdersRejectWrites() throws Exception {
    long id = create(unit(), ref(), 4);
    String old = "/api/shopfloor/work-orders/" + id + "/reports";
    var form = Map.of("operationName", "业务核验", "goodQty", 1, "defectQty", 1, "remark", "历史接口回归");
    checkCode(200, call("operator", old, form));
    assertEquals(1, expect(200, "admin", root + "/" + id, null).path("item").path("done").asInt());
    db.update("UPDATE serviceagent_work_record SET status='PAUSED' WHERE id=?", id);
    checkCode(400, call("operator", old, form));
    var p = new LinkedHashMap<>(report(1, UUID.randomUUID().toString()));
    p.put("expectedDone", 1);
    p.put("expectedIssues", 1);
    p.put("expectedState", "PAUSED");
    expect(400, "operator", root + "/" + id + "/reports", p);
    assertEquals(
        1,
        db.queryForObject("SELECT COUNT(*) FROM ops_receipt WHERE order_id=?", Integer.class, id));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private void checkCode(int status, HttpResponse<String> result) {
    assertEquals(status, result.statusCode(), result.body());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void exceptionHistoryIsLimitedByUnitAndOwner() throws Exception {
    String ref = ref(), unit = unit();
    String second =
        db.queryForObject(
            "SELECT code FROM serviceagent_operating_unit WHERE active=TRUE AND code<>? ORDER BY"
                + " code LIMIT 1",
            String.class,
            unit);
    long order = create(unit, ref, 6);
    long outside = create(second, ref(), 6);
    var initial = new LinkedHashMap<>(json.readValue(SNAPSHOT, Map.class));
    initial.put("id", ref);
    String api = "/api/operations-review/cases";
    var request =
        new LinkedHashMap<String, Object>(
            Map.of("unit", unit, "row", initial, "asOf", "2026-10-23", "note", "独立记录一组异常情况"));
    String self = expect(200, "operator", api, request).path("id").asString();
    request.put("asOf", "2026-10-24");
    String supervisor = expect(200, "planner", api, request).path("id").asString();
    request.put("unit", second);
    String other = expect(200, "planner", api, request).path("id").asString();
    var own = expect(200, "operator", root + "/" + order, null).path("exceptions");
    assertEquals(1, own.size());
    assertEquals(self, own.get(0).path("ref").asString());
    assertFalse(own.toString().contains(supervisor));
    var check = expect(200, "quality", root + "/" + order, null).path("exceptions");
    assertEquals(2, check.size());
    assertTrue(check.toString().contains(supervisor));
    assertFalse(check.toString().contains(other));
    assertEquals(0, expect(200, "planner", root + "/" + outside, null).path("exceptions").size());
    assertEquals(
        0, expect(200, "operator", root + "/" + order, null).path("item").path("done").asInt());
  }

  private static final String SNAPSHOT =
      """
{"id": "ITEM-001", "backlog": "100", "incoming": "80", "minutesPerCase": "10", "agents": "5", "minutesPerAgent": "300", "reservedPct": "10"}
""";

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void fractionalOrCoercedCountsCannotMutateBalances() throws Exception {
    String org = unit(), name = ref();
    var draft = new LinkedHashMap<>(plan(org, name, 10));
    draft.put("plan", 2.7);
    expect(400, "planner", root, draft);
    long id = create(org, name, 10);
    for (Object invalid : List.of(true, 3.7, "4", 2147483648L)) {
      var body = new LinkedHashMap<>(report(1, UUID.randomUUID().toString()));
      body.put("good", invalid);
      expect(400, "operator", root + "/" + id + "/reports", body);
      var legacy =
          Map.of("operationName", "核对无效输入", "goodQty", invalid, "defectQty", 0, "remark", "不得过账");
      checkCode(400, call("operator", "/api/shopfloor/work-orders/" + id + "/reports", legacy));
    }
    assertEquals(
        0,
        db.queryForObject(
            "SELECT completed_qty FROM serviceagent_work_record WHERE id=?", Integer.class, id));
    assertEquals(
        0,
        db.queryForObject(
            "SELECT COUNT(*) FROM serviceagent_activity_record WHERE work_record_id=?",
            Integer.class,
            id));
    assertEquals(
        0,
        db.queryForObject("SELECT COUNT(*) FROM ops_receipt WHERE order_id=?", Integer.class, id));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> change(String action, int revision, int done, String state) {
    return new LinkedHashMap<>(
        Map.of(
            "action",
            action,
            "revision",
            revision,
            "expectedDone",
            done,
            "expectedIssues",
            done == 0 ? 0 : 1,
            "expectedState",
            state,
            "note",
            "客户重新确认服务要求"));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void pauseReviseResumeAndPreserveReceipt() throws Exception {
    long id = create(unit(), ref(), 10);
    String task = root + "/" + id,
        path = task + "/interventions",
        key = UUID.randomUUID().toString();
    var initial = report(4, key);
    assertEquals(40, expect(200, "operator", task + "/reports", initial).path("progress").asInt());
    var pause = change("PAUSE", 0, 4, "RUNNING");
    expect(403, "operator", path, pause);
    expect(403, "quality", path, pause);
    expect(409, "planner", path, change("PAUSE", 0, 0, "RELEASED"));
    expect(400, "planner", path, change("REPLAN", 0, 4, "RUNNING"));
    expect(200, "planner", path, pause);
    expect(409, "planner", path, pause);
    var step = new LinkedHashMap<>(report(1, UUID.randomUUID().toString()));
    step.put("expectedDone", 4);
    step.put("expectedIssues", 1);
    step.put("expectedState", "PAUSED");
    expect(409, "operator", task + "/reports", step);
    step.put("revision", 1);
    expect(400, "operator", task + "/reports", step);
    var adjust = change("REPLAN", 1, 4, "PAUSED");
    adjust.put("date", LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(7).toString());
    adjust.put("plan", 4);
    expect(400, "planner", path, adjust);
    adjust.put("plan", 8);
    expect(200, "planner", path, adjust);
    assertEquals(40, expect(200, "operator", task + "/reports", initial).path("progress").asInt());
    var snapshot = expect(200, "operator", task, null);
    assertEquals(50, snapshot.path("item").path("progress").asInt());
    assertEquals("PAUSED", snapshot.path("item").path("state").asString());
    assertEquals(2, snapshot.path("revision").asInt());
    var latest = snapshot.path("changes").get(0);
    assertEquals("planner", latest.path("actor").asString());
    assertEquals(10, latest.path("oldPlan").asInt());
    assertEquals(8, latest.path("newPlan").asInt());
    expect(409, "planner", path, change("RESUME", 1, 4, "PAUSED"));
    assertEquals(
        "RUNNING",
        expect(200, "planner", path, change("RESUME", 2, 4, "PAUSED")).path("state").asString());
    step.put("expectedState", "RUNNING");
    step.put("revision", 0);
    expect(409, "operator", task + "/reports", step);
    step.put("revision", 3);
    step.put("good", 4);
    expect(200, "operator", task + "/reports", step);
    var terminal = change("PAUSE", 3, 8, "COMPLETED");
    terminal.put("expectedIssues", 2);
    expect(400, "planner", path, terminal);
    assertEquals(3, expect(200, "planner", task, null).path("revision").asInt());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void twoSupervisorsCannotOverwriteAndHistoryHasStablePages() throws Exception {
    long id = create(unit(), ref(), 7);
    String task = root + "/" + id, path = task + "/interventions";
    var data = change("PAUSE", 0, 0, "RELEASED");
    for (Object value : List.of(0.1, "0", true, -1)) {
      data.put("revision", value);
      expect(400, "planner", path, data);
    }
    data.put("revision", 0);
    data.put("note", "   ");
    expect(400, "planner", path, data);
    data.put("note", "现场准备不足，暂停任务");
    var go = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var a =
          pool.submit(
              () -> {
                go.await();
                return call("planner", path, data).statusCode();
              });
      var b =
          pool.submit(
              () -> {
                go.await();
                return call("admin", path, data).statusCode();
              });
      go.countDown();
      assertEquals(
          List.of(200, 409), java.util.stream.Stream.of(a.get(), b.get()).sorted().toList());
    }
    for (int i = 1; i <= 20; i++) {
      boolean paused = i % 2 == 1;
      expect(
          200,
          "planner",
          path,
          change(paused ? "RESUME" : "PAUSE", i, 0, paused ? "PAUSED" : "RELEASED"));
    }
    var v = expect(200, "operator", task, null);
    assertEquals(21, v.path("revision").asInt());
    assertEquals(20, v.path("changes").size());
    var older = expect(200, "operator", path + "?before=2", null);
    assertEquals(1, older.size());
    assertEquals(1, older.get(0).path("revision").asInt());
    expect(400, "operator", path + "?before=0", null);
    expect(403, "operator", root + "/9223372036854775807/interventions?before=2", null);
    assertEquals(
        "RELEASED",
        expect(200, "planner", path, change("RESUME", 21, 0, "PAUSED")).path("state").asString());
  }
}
