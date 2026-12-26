/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.operations;

import static org.junit.jupiter.api.Assertions.*;

import cn.zhuatech.serviceagent.security.JwtService;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * 真 HTTP、认证、事务、独立复核与并发冲突。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
 * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReviewDeskHttpTest {
  @LocalServerPort int port;
  @Autowired JwtService jwt;
  @Autowired JdbcTemplate db;
  private final HttpClient client = HttpClient.newHttpClient();
  private final JsonMapper json = JsonMapper.builder().build();
  private static final String INITIAL =
      """
{"id": "ITEM-001", "backlog": "100", "incoming": "80", "minutesPerCase": "10", "agents": "5", "minutesPerAgent": "300", "reservedPct": "10"}
""";
  private static final String REPAIRED =
      """
{"id": "ITEM-001", "backlog": "100", "incoming": "80", "minutesPerCase": "10", "agents": "9", "minutesPerAgent": "300", "reservedPct": "10"}
""";

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String code() {
    return "E-" + UUID.randomUUID();
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> line(String source, String id) {
    var row = OpsInput.parse(source);
    row.put("id", id);
    return row;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String unit() {
    return db.queryForObject(
        "SELECT operating_unit_code FROM serviceagent_user WHERE username='operator'",
        String.class);
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> create(String id) {
    return new LinkedHashMap<>(
        Map.of("row", line(INITIAL, id), "asOf", "2026-10-23", "unit", unit(), "note", "初次复核记录"));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> command(String action, int version) {
    return Map.of("action", action, "version", version, "note", "已核对相关证据");
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> submit(String id, int version) {
    var input = new LinkedHashMap<>(command("SUBMIT", version));
    input.put("row", line(REPAIRED, id));
    return input;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private HttpResponse<String> send(String user, String path, Object body) throws Exception {
    var req =
        HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/operations-review/cases" + path))
            .timeout(java.time.Duration.ofSeconds(20));
    if (user != null) req.header("Authorization", "Bearer " + jwt.generate(user));
    if (body != null)
      req.header("Content-Type", "application/json")
          .POST(
              HttpRequest.BodyPublishers.ofString(
                  body instanceof String s ? s : json.writeValueAsString(body)));
    return client.send(req.build(), HttpResponse.BodyHandlers.ofString());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String check(int status, String user, String path, Object body) throws Exception {
    var res = send(user, path, body);
    assertEquals(status, res.statusCode(), res.body());
    return res.body();
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private String open(String user, String ref) throws Exception {
    return json.readTree(check(200, user, "", create(ref))).path("data").path("id").asString();
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void fullCycleAndSeparation() throws Exception {
    String ref = code(), id = open("operator", ref);
    String action = "/" + id + "/actions";
    check(409, "operator", "", create(ref));
    check(403, "quality", action, command("CLOSE", 0));
    check(400, "operator", action, submit(code(), 0));
    check(200, "operator", action, submit(ref, 0));
    check(403, "operator", action, command("CLOSE", 1));
    check(409, "quality", action, command("RETURN", 0));
    check(200, "quality", action, command("RETURN", 1));
    check(200, "planner", action, command("CLAIM", 2));
    check(403, "operator", action, submit(ref, 3));
    check(200, "planner", action, submit(ref, 3));
    check(200, "quality", action, command("CLOSE", 4));
    check(403, "admin", action, command("CLAIM", 5));
    var detail = json.readTree(check(200, "operator", "/" + id, null)).path("data");
    assertEquals("CLOSED", detail.path("ticket").path("state").asString());
    assertEquals(6, detail.path("events").size());
    assertEquals("PASS", detail.path("events").get(4).path("evidence").path("decision").asString());
    assertEquals(0, detail.path("actions").size());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void scopeAndUntrustedMetrics() throws Exception {
    check(401, null, "", null);
    String ref = code(), id = open("planner", ref);
    check(403, "operator", "/" + id, null);
    check(403, "operator", "/" + id + "/actions", command("CLAIM", 0));
    assertFalse(check(200, "operator", "?search=" + ref, null).contains(id));
    assertTrue(check(200, "planner", "?search=" + ref, null).contains(id));
    check(403, "operator", "?focus=REVIEW", null);
    check(400, "planner", "?page=0", null);
    check(400, "planner", "?search=%25", null);
    check(403, "quality", "", create(code()));
    var bad = create(code());
    bad.put("unit", "OTHER");
    check(403, "operator", "", bad);
    bad.put("unit", unit());
    bad.put("decision", "HOLD");
    check(400, "operator", "", bad);
    check(400, "operator", "", "{\"unit\":\"a\",\"unit\":\"b\"}");
    check(400, "operator", "", "x".repeat(32769));
    check(
        400,
        "operator",
        "",
        Map.of("row", line(REPAIRED, ref), "unit", unit(), "asOf", "2026-10-23", "note", "无异常不登记"));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void policyStaysLockedAndCreatorCannotApprove() throws Exception {
    String ref = code(), id = open("admin", ref), path = "/" + id + "/actions";
    var bad = submit(ref, 0);
    bad.put("row", line(INITIAL, ref));
    check(400, "admin", path, bad);
    var row = line(REPAIRED, ref);
    row.put("reservedPct", "999999999");
    bad.put("row", row);
    check(400, "admin", path, bad);
    assertEquals(
        1, json.readTree(check(200, "admin", "/" + id, null)).path("data").path("events").size());
    check(200, "admin", path, submit(ref, 0));
    check(403, "admin", path, command("CLOSE", 1));
    check(200, "quality", path, command("CLOSE", 1));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void onlyOneReviewerWins() throws Exception {
    String ref = code(), id = open("operator", ref), path = "/" + id + "/actions";
    check(200, "operator", path, submit(ref, 0));
    var start = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var left =
          pool.submit(
              () -> {
                start.await();
                return send("quality", path, command("CLOSE", 1)).statusCode();
              });
      var right =
          pool.submit(
              () -> {
                start.await();
                return send("admin", path, command("RETURN", 1)).statusCode();
              });
      start.countDown();
      assertEquals(
          List.of(200, 409), java.util.stream.Stream.of(left.get(), right.get()).sorted().toList());
    }
    assertEquals(
        3,
        db.queryForObject(
            "SELECT COUNT(*) FROM ops_case_event WHERE case_id=?", Integer.class, id));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void duplicateOpenIsAtomic() throws Exception {
    String ref = code();
    var input = create(ref);
    var start = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var first =
          pool.submit(
              () -> {
                start.await();
                return send("operator", "", input).statusCode();
              });
      var second =
          pool.submit(
              () -> {
                start.await();
                return send("operator", "", input).statusCode();
              });
      start.countDown();
      assertEquals(
          List.of(200, 409),
          java.util.stream.Stream.of(first.get(), second.get()).sorted().toList());
    }
    assertEquals(
        1,
        db.queryForObject(
            """
            SELECT COUNT(*) FROM ops_case_event e JOIN ops_case t ON e.case_id=t.case_id
            WHERE t.record_id=?
            """,
            Integer.class,
            ref));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void originalValuesAreFrozenAfterCorrection() throws Exception {
    String ref = code(), id = open("operator", ref);
    check(200, "operator", "/" + id + "/actions", submit(ref, 0));
    var evidence = json.readTree(check(200, "quality", "/" + id, null)).path("data").path("events");
    assertEquals(2, evidence.size());
    assertEquals("OPEN", evidence.get(0).path("action_code").asString());
    assertEquals("operator", evidence.get(0).path("actor_name").asString());
    assertEquals("SUBMIT", evidence.get(1).path("action_code").asString());
    for (String key : line(INITIAL, ref).keySet()) {
      assertEquals(
          line(INITIAL, ref).get(key).toString(),
          evidence.get(0).path("evidence").path("input").path(key).asString());
      assertEquals(
          line(REPAIRED, ref).get(key).toString(),
          evidence.get(1).path("evidence").path("input").path(key).asString());
    }
    var detail =
        json.readTree(check(200, "quality", "?search=" + ref + "&focus=REVIEW", null)).path("data");
    assertEquals(1, detail.path("total").asInt());
    assertFalse(detail.path("rows").get(0).has("events"));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void staleOwnerAndInvalidVersionHaveNoSideEffects() throws Exception {
    String ref = code(), id = open("operator", ref), path = "/" + id + "/actions";
    var bad = new LinkedHashMap<>(command("CLAIM", 0));
    for (Object version : List.of(-1, 1.5, "0", true)) {
      bad.put("version", version);
      check(400, "planner", path, bad);
    }
    check(200, "planner", path, command("CLAIM", 0));
    check(409, "operator", path, submit(ref, 0));
    check(403, "operator", path, submit(ref, 1));
    assertEquals(
        2,
        db.queryForObject(
            "SELECT COUNT(*) FROM ops_case_event WHERE case_id=?", Integer.class, id));
    assertEquals(
        1, db.queryForObject("SELECT revision FROM ops_case WHERE case_id=?", Integer.class, id));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void sameKeyCannotBeOpenedWithDifferentCasingOrWhitespace() throws Exception {
    String ref = code(), id = open("operator", ref);
    check(409, "operator", "", create(ref.toLowerCase(Locale.ROOT)));
    check(409, "operator", "", create(" " + ref + " "));
    assertEquals(
        1,
        json.readTree(check(200, "operator", "?search=" + ref.toLowerCase(Locale.ROOT), null))
            .path("data")
            .path("total")
            .asInt());
    assertEquals(
        1,
        json.readTree(check(200, "operator", "/" + id, null)).path("data").path("events").size());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void agingAndEscapedPrefixRespectBusinessKey() throws Exception {
    String base = code(), ref = base + "_A";
    String id = open("operator", ref);
    open("operator", base + "BA");
    db.update(
        "UPDATE ops_case SET due_on=? WHERE case_id=?", java.sql.Date.valueOf("2020-01-01"), id);
    var queue =
        json.readTree(check(200, "operator", "?search=" + base + "_&focus=LATE", null))
            .path("data");
    assertEquals(1, queue.path("total").asInt());
    assertTrue(queue.path("rows").get(0).path("overdue").asBoolean());
    check(200, "operator", "/" + id + "/actions", submit(ref, 0));
    check(200, "quality", "/" + id + "/actions", command("CLOSE", 1));
    assertEquals(
        0,
        json.readTree(check(200, "operator", "?search=" + base + "_&focus=LATE", null))
            .path("data")
            .path("total")
            .asInt());
    assertEquals(
        1,
        json.readTree(check(200, "operator", "?search=" + base + "_&state=CLOSED", null))
            .path("data")
            .path("total")
            .asInt());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void deadlinesUseBusinessDaysAndInheritSearchRoleAndOwnership() throws Exception {
    String ref = code(), id = open("planner", ref);
    String q = "?search=" + ref + "&band=";
    var today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"));
    String[] names = {"OVERDUE", "TODAY", "NEXT3", "NEXT3", "LATER"};
    int[] offsets = {-1, 0, 1, 3, 4};
    for (int k = 0; k < offsets.length; k++) {
      db.update(
          "UPDATE ops_case SET due_on=? WHERE case_id=?",
          java.sql.Date.valueOf(today.plusDays(offsets[k])),
          id);
      var row = json.readTree(check(200, "planner", q + names[k], null)).path("data");
      assertEquals(1, row.path("total").asInt());
      assertEquals(1, row.path("bands").path(names[k]).asInt());
      assertEquals(id, row.path("rows").get(0).path("ticket").path("id").asString());
      assertEquals(
          0,
          json.readTree(check(200, "planner", q + "ARCHIVED", null))
              .path("data")
              .path("total")
              .asInt());
      var other = json.readTree(check(200, "operator", q + names[k], null)).path("data");
      assertEquals(0, other.path("bands").path(names[k]).asInt());
      assertEquals(0, other.path("total").asInt());
    }
    check(400, "planner", q + "UNKNOWN", null);
    check(403, "operator", q + "ALL&focus=REVIEW", null);
    db.update(
        "UPDATE ops_case SET state='CLOSED',due_on=? WHERE case_id=?",
        java.sql.Date.valueOf(today.minusDays(2)),
        id);
    var closed = json.readTree(check(200, "planner", q + "ARCHIVED", null)).path("data");
    assertEquals(1, closed.path("total").asInt());
    assertEquals(0, closed.path("bands").path("OVERDUE").asInt());
    assertEquals(
        0,
        json.readTree(check(200, "planner", q + "ALL&focus=LATE", null))
            .path("data")
            .path("total")
            .asInt());
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> group(String... ids) {
    var payload = create(ids[0]);
    payload.remove("row");
    payload.put("records", java.util.Arrays.stream(ids).map(i -> line(INITIAL, i)).toList());
    return payload;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void atomicRegistrationValidatesEveryRowAndPermission() throws Exception {
    String a = code(), b = code(), c = code(), existing = code();
    var payload = group(a, b);
    check(401, null, "/batch", payload);
    check(403, "quality", "/batch", payload);
    payload.put("unit", "INVALID");
    check(403, "operator", "/batch", payload);
    check(400, "planner", "/batch", Map.of());
    check(400, "operator", "/batch", group(a, a.toLowerCase(java.util.Locale.ROOT)));
    var ok = group(a, b);
    ok.put("records", List.of(line(INITIAL, a), line(REPAIRED, b)));
    assertTrue(check(400, "operator", "/batch", ok).contains("第 2 条"));
    assertEquals(
        0,
        json.readTree(check(200, "operator", "?search=" + a, null))
            .path("data")
            .path("total")
            .asInt());
    var tooMany = group(a);
    tooMany.put("records", java.util.Collections.nCopies(21, line(INITIAL, a)));
    check(400, "operator", "/batch", tooMany);
    var empty = group(b);
    empty.put("records", List.of());
    check(400, "operator", "/batch", empty);
    var fake = group(a, b);
    fake.put("decision", "PASS");
    check(400, "operator", "/batch", fake);
    String single = open("operator", existing);
    assertTrue(check(409, "operator", "/batch", group(a, b, existing)).contains("第 3 条"));
    assertEquals(
        1,
        json.readTree(check(200, "operator", "/" + single, null))
            .path("data")
            .path("events")
            .size());
    var saved =
        json.readTree(check(200, "operator", "/batch", group(a, b, c)))
            .path("data")
            .path("registered");
    assertEquals(3, saved.size());
    for (int i = 0; i < saved.size(); i++) {
      String key = saved.get(i).path("id").asString();
      assertEquals(List.of(a, b, c).get(i), saved.get(i).path("record").asString());
      var record = json.readTree(check(200, "operator", "/" + key, null)).path("data");
      assertEquals(1, record.path("events").size());
      assertEquals("OPEN", record.path("ticket").path("state").asString());
      assertNotEquals("PASS", record.path("ticket").path("severity").asString());
    }
    check(409, "operator", "/batch", group(a, b, c));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @Test
  void concurrentBatchHasOneWinnerAndNoPartialRegistration() throws Exception {
    String first = code(), second = code(), third = code();
    var go = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var left =
          pool.submit(
              () -> {
                go.await();
                return send("operator", "/batch", group(first, second)).statusCode();
              });
      var right =
          pool.submit(
              () -> {
                go.await();
                return send("operator", "/batch", group(third, second)).statusCode();
              });
      go.countDown();
      assertEquals(
          List.of(200, 409), java.util.stream.Stream.of(left.get(), right.get()).sorted().toList());
    }
    int count = 0;
    for (String key : List.of(first, second, third)) {
      var hits =
          json.readTree(check(200, "operator", "?search=" + key, null))
              .path("data")
              .path("total")
              .asInt();
      if (key.equals(second)) assertEquals(1, hits);
      count += hits;
    }
    assertEquals(2, count);
  }
}
