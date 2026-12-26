/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.workspace;

import cn.zhuatech.serviceagent.common.BusinessException;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
@RestController
@RequestMapping("/api/execution/orders")
public class ExecutionController {
  private final WorkQueue queue;
  private final ProgressLedger ledger;
  private final OrderIntervention intervention;

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public ExecutionController(
      WorkQueue queue, ProgressLedger ledger, OrderIntervention intervention) {
    this.intervention = intervention;
    this.queue = queue;
    this.ledger = ledger;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @GetMapping
  public ResponseEntity<?> list(
      @RequestParam(defaultValue = "ALL") String state,
      @RequestParam(defaultValue = "") String q,
      @RequestParam(defaultValue = "") String unit,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @RequestParam(defaultValue = "false") boolean late,
      @RequestParam(defaultValue = "1") int page) {
    return data(queue.page(state, q, unit, from, to, late, page));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @GetMapping("/{id}")
  public ResponseEntity<?> detail(
      @PathVariable long id, @RequestParam(defaultValue = "1") int page) {
    return data(queue.detail(id, page));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @PostMapping
  public ResponseEntity<?> create(@RequestBody WorkQueue.Plan request) {
    return data(Map.of("id", queue.create(request)));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @PostMapping("/{id}/interventions")
  public ResponseEntity<?> change(
      @PathVariable long id, @RequestBody OrderIntervention.Change body) {
    return data(intervention.execute(id, body));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @GetMapping("/{id}/interventions")
  public ResponseEntity<?> history(@PathVariable long id, @RequestParam int before) {
    return data(queue.earlier(id, before));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @PostMapping("/{id}/reports")
  public ResponseEntity<?> report(@PathVariable long id, @RequestBody WorkQueue.Report r) {
    if (r.key() == null
        || r.expectedDone() == null
        || r.expectedIssues() == null
        || r.expectedState() == null) throw new BusinessException("提交时需要请求号以及原任务的当前进度、异常数和状态");
    return data(
        ledger.record(
            id,
            r.step(),
            r.good(),
            r.issues(),
            r.note(),
            r.key(),
            new ProgressLedger.Quantity(
                r.expectedDone(), r.expectedIssues(), r.expectedState(), r.revision())));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private ResponseEntity<?> data(Object values) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(Map.of("success", true, "data", values));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @ExceptionHandler({
    ProgressLedger.Conflict.class,
    ProgressLedger.Denied.class,
    BusinessException.class,
    org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
    org.springframework.http.converter.HttpMessageNotReadableException.class
  })
  public ResponseEntity<?> fail(RuntimeException e) {
    boolean denied = e instanceof ProgressLedger.Denied,
        conflict = e instanceof ProgressLedger.Conflict;
    String msg =
        denied
            ? "部门或岗位无权操作该任务"
            : conflict || e instanceof BusinessException ? e.getMessage() : "请核对日期、数量及参数格式";
    return ResponseEntity.status(denied ? 403 : conflict ? 409 : 400)
        .cacheControl(CacheControl.noStore())
        .body(Map.of("success", false, "message", msg));
  }
}
