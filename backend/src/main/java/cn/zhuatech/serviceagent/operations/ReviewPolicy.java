/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.operations;

import java.math.BigDecimal;
import java.util.*;

/**
 * 独立于输入表单的领域复核约束。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
 */
final class ReviewPolicy {
  static final List<String> FIXED = List.of("reservedPct");
  static final String PROOF = "填写增援排班和积压消化记录";
  static final int URGENT = 1;
  static final int REGULAR = 2;

  private ReviewPolicy() {}

  /**
   * 锁定业务口径，允许精度相等的十进制文本。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/
   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
   */
  static void compare(Map<String, Object> initial, Map<String, Object> candidate) {
    for (String field : FIXED) {
      Object oldValue = initial.get(field);
      Object newValue = candidate.get(field);
      if (oldValue == null || newValue == null) {
        throw new IllegalArgumentException("原始数据缺少核对字段：" + field);
      }
      if (!oldValue.toString().equals(newValue.toString())
          && !equalNumber(oldValue.toString(), newValue.toString())) {
        throw new IllegalArgumentException("不能修改复核口径：" + field);
      }
    }
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  private static boolean equalNumber(String a, String b) {
    try {
      return new BigDecimal(a).compareTo(new BigDecimal(b)) == 0;
    } catch (NumberFormatException ignored) {
      return false;
    }
  }
}
