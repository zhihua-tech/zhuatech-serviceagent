/* Copyright 2026 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ */
package cn.zhuatech.serviceagent.service;
import cn.zhuatech.serviceagent.workspace.ExecutionScope;
import cn.zhuatech.serviceagent.workspace.ProgressLedger;

import cn.zhuatech.serviceagent.common.BusinessException; import cn.zhuatech.serviceagent.dto.ServiceAgentDto.*; import cn.zhuatech.serviceagent.model.*; import cn.zhuatech.serviceagent.repository.*; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import java.util.*;
/**
 * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
 */
@Service @Transactional(readOnly=true) public class ServiceAgentService {
    private final ExecutionScope scope;
    private final ProgressLedger ledger;
 private final WorkRecordRepository records; private final ActivityRecordRepository activities; private final ResourceRegisterRepository resources; private final ReviewRecordRepository reviews; private final CurrentUserService current;
 /**
  * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
  */
 public ServiceAgentService(WorkRecordRepository records,ActivityRecordRepository activities,ResourceRegisterRepository resources,ReviewRecordRepository reviews,CurrentUserService current, ExecutionScope scope, ProgressLedger ledger) {
    this.scope=scope;
    this.ledger=ledger;
    this.records=records;this.activities=activities;this.resources=resources;this.reviews=reviews;this.current=current;}
 /**
  * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
  */
 @Transactional(readOnly=true) public Dashboard shopfloorDashboard(){
      return dashboard(scope.orders());
    }
 /**
  * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
  */
 @Transactional(readOnly=true) public Dashboard adminDashboard(){
      return dashboard(scope.orders());
    }
 /**
  * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
  */
 @Transactional(readOnly=true) public List<WorkRecordView> workRecords(){
      return scope.orders().stream().map(this::view).toList();
    }
 /**
  * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
  */
 @Transactional public ReportResult report(Long id,ReportRequest request){
      var receipt=ledger.record(id,request.operationName(),request.goodQty(),request.defectQty(),request.remark(),null,null);
      return new ReportResult(receipt.record(),receipt.done(),receipt.issues(),receipt.progress(),receipt.state());
    }
 /**
  * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
  */
 private Dashboard dashboard(List<WorkRecord> list){long planned=list.stream().mapToLong(WorkRecord::getPlannedQty).sum(),done=list.stream().mapToLong(WorkRecord::getCompletedQty).sum(),risks=list.stream().mapToLong(WorkRecord::getDefectQty).sum();int rate=planned==0?0:Math.round(done*100f/planned);List<Metric> metrics=List.of(new Metric("今日服务工单",String.format("%,d",planned),list.size()+" 个服务队列","blue"),new Metric("首次响应进度",rate+"%",String.format("%,d / %,d",done,planned),"green"),new Metric("回复采纳率",String.format("%.1f%%",done+risks==0?100d:done*100d/(done+risks)),risks+" 个回复待修订","warn"),new Metric("高风险待接管",scope.resources().stream().filter(r -> r.getStatus()==ResourceRegister.Status.ALARM).count()+"",scope.pendingCount()+" 项等待主管","red"));return new Dashboard(metrics,list.stream().map(this::view).toList(),scope.resources().stream().map(e->new ControlView(e.getCode(),e.getName(),e.getOperatingUnit().getName(),e.getStatus().name(),e.getOee(),e.getLastHeartbeat())).toList(),scope.reviews().stream().map(i->new ReviewRecordView(i.getReviewRecordNo(),i.getWorkRecord().getRecordNo(),i.getWorkRecord().getSubjectName(),i.getReviewRecordType(),i.getReviewRecordQty(),i.getDefectQty(),i.getResult().name(),i.getInspector())).toList());}
 /**
  * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
  */
 private WorkRecordView view(WorkRecord o){return new WorkRecordView(o.getId(),o.getRecordNo(),o.getSubjectCode(),o.getSubjectName(),o.getOperatingUnit().getName(),o.getOperatingUnit().getWorkshop(),o.getPlannedQty(),o.getCompletedQty(),o.getDefectQty(),o.getDueDate(),o.getStatus().name(),o.getVersionNo(),progress(o));}
 /**
  * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
  */
 private int progress(WorkRecord o){return o.getPlannedQty()==0?0:Math.min(100,Math.round(o.getCompletedQty()*100f/o.getPlannedQty()));}
}
