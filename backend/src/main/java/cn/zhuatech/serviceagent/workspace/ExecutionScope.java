/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
package cn.zhuatech.serviceagent.workspace;

import cn.zhuatech.serviceagent.model.*;
import cn.zhuatech.serviceagent.repository.*;
import cn.zhuatech.serviceagent.common.BusinessException;
import cn.zhuatech.serviceagent.service.CurrentUserService;
import java.util.*;
import org.springframework.stereotype.Service;

/** 用服务器上的有效组织绑定限定任务、资源和复核记录的共同数据范围。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
@Service
public class ExecutionScope {
  private final CurrentUserService current;
  private final OperatingUnitRepository units;
  private final WorkRecordRepository orders;
  private final ResourceRegisterRepository equipment;
  private final ReviewRecordRepository reviews;

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public ExecutionScope(CurrentUserService current, OperatingUnitRepository units, WorkRecordRepository orders,
                        ResourceRegisterRepository equipment, ReviewRecordRepository reviews) {
    this.current=current;
    this.units=units;
    this.orders=orders;
    this.equipment=equipment;
    this.reviews=reviews;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public UserAccount actor() {
    var user=current.get();
    String code=user.getOperatingUnitCode();
    if (!user.isEnabled()
        || code==null && user.getRole()==UserAccount.Role.DOMAIN_USER
        || code!=null && units.findByCode(code).filter(u -> u.isActive() && u.getCode().equals(code)).isEmpty())
      throw new BusinessException("账号或部门不可用，请联系管理员");
    return user;
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public boolean includes(UserAccount actor,OperatingUnit unit) {
    String code=actor.getOperatingUnitCode();
    return unit.isActive() && (code==null ? actor.getRole()!=UserAccount.Role.DOMAIN_USER : code.equals(unit.getCode()));
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public List<WorkRecord> orders() {
    String code=actor().getOperatingUnitCode();
    return code==null ? orders.findByOperatingUnitActiveTrueOrderByDueDateAscIdAsc()
      : orders.findByOperatingUnitCodeAndOperatingUnitActiveTrueOrderByDueDateAscIdAsc(code);
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public List<ResourceRegister> resources() {
    String code=actor().getOperatingUnitCode();
    return code==null?equipment.findByOperatingUnitActiveTrueOrderByCodeAsc()
        :equipment.findByOperatingUnitCodeAndOperatingUnitActiveTrueOrderByCodeAsc(code);
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public List<ReviewRecord> reviews() {
    String code=actor().getOperatingUnitCode();
    return code==null?reviews.findTop10ByWorkRecordOperatingUnitActiveTrueOrderByIdDesc()
        :reviews.findTop10ByWorkRecordOperatingUnitCodeAndWorkRecordOperatingUnitActiveTrueOrderByIdDesc(code);
  }

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  public long pendingCount() {
    String code=actor().getOperatingUnitCode();
    return code==null?reviews.countByWorkRecordOperatingUnitActiveTrueAndResult(ReviewRecord.Result.PENDING)
        :reviews.countByWorkRecordOperatingUnitCodeAndWorkRecordOperatingUnitActiveTrueAndResult(code,ReviewRecord.Result.PENDING);
  }
}
