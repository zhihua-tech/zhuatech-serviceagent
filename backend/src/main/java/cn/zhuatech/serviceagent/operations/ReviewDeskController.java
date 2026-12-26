/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.operations;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
@RestController
@RequestMapping("/api/operations-review/cases")
public class ReviewDeskController {
  private final ReviewDesk desk;

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public ReviewDeskController(ReviewDesk desk) {
    this.desk = desk;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @GetMapping
  public ResponseEntity<?> list(
      Authentication auth,
      @RequestParam(defaultValue = "ALL") String state,
      @RequestParam(defaultValue = "ALL") String focus,
      @RequestParam(defaultValue = "") String search,
      @RequestParam(defaultValue = "ALL") String band,
      @RequestParam(defaultValue = "1") int page) {
    return ok(desk.list(auth.getName(), state, focus, search, page, band));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @GetMapping("/{id}")
  public ResponseEntity<?> detail(Authentication auth, @PathVariable String id) {
    return ok(desk.detail(auth.getName(), id));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @PostMapping(consumes = "application/json")
  public ResponseEntity<?> create(Authentication auth, HttpServletRequest req) {
    return ok(Map.of("id", desk.create(auth.getName(), body(req))));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @PostMapping(value = "/batch", consumes = "application/json")
  public ResponseEntity<?> batch(Authentication auth, HttpServletRequest req) {
    return ok(Map.of("registered", desk.createBatch(auth.getName(), body(req))));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @PostMapping(value = "/{id}/actions", consumes = "application/json")
  public ResponseEntity<?> act(
      Authentication auth, @PathVariable String id, HttpServletRequest req) {
    return ok(Map.of("id", desk.change(auth.getName(), id, body(req))));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private Map<String, Object> body(HttpServletRequest req) {
    try {
      var bytes = req.getInputStream().readNBytes(32769);
      if (bytes.length > 32768) throw new IllegalArgumentException("单次提交不能超过32 KiB");
      return OpsInput.parse(
          StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
    } catch (java.io.IOException ex) {
      throw new IllegalArgumentException("请检查请求编码");
    }
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private ResponseEntity<?> ok(Object data) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(Map.of("success", true, "data", data));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  @ExceptionHandler({
    ReviewDesk.Denied.class,
    ReviewDesk.Conflict.class,
    IllegalArgumentException.class
  })
  public ResponseEntity<?> failure(RuntimeException e) {
    boolean denied = e instanceof ReviewDesk.Denied;
    return ResponseEntity.status(denied ? 403 : e instanceof ReviewDesk.Conflict ? 409 : 400)
        .cacheControl(CacheControl.noStore())
        .body(Map.of("success", false, "message", denied ? "当前账号不可访问该记录或执行此操作" : e.getMessage()));
  }
}
