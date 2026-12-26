/* Copyright 2026 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ */
package cn.zhuatech.serviceagent.repository; import cn.zhuatech.serviceagent.model.WorkRecord; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
/**
 * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
 */
public interface WorkRecordRepository extends JpaRepository<WorkRecord,Long>{/**
                                                                              * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
                                                                              */
List<WorkRecord> findAllByOrderByDueDateAsc();/**
                                                                                                                            * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
                                                                                                                            */
List<WorkRecord> findByOperatingUnitCodeOrderByDueDateAsc(String code);/**
                                                                                                                                                                                                   * 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。
                                                                                                                                                                                                   */
long countByStatus(WorkRecord.Status status);
  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  java.util.List<WorkRecord> findByOperatingUnitActiveTrueOrderByDueDateAscIdAsc();

  /** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
  java.util.List<WorkRecord> findByOperatingUnitCodeAndOperatingUnitActiveTrueOrderByDueDateAscIdAsc(String code);
}
