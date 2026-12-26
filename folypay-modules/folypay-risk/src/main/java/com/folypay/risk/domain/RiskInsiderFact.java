package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 门店与员工经手申请事实 risk_insider_fact，供通过率、坏账率、操作时段与客户集中度统计。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_insider_fact")
public class RiskInsiderFact extends BaseEntity {

    /** 事实ID */
    @TableId("fact_id")
    private Long factId;
    /** 事实编号 */
    private String factNo;
    /** 决策ID */
    private Long decisionId;
    /** 申请ID */
    private Long applyId;
    /** 客户ID */
    private Long customerId;
    /** 决策场景 */
    private String sceneCode;
    /** 产品ID */
    private Long productId;
    /** 门店标识 */
    private String storeId;
    /** 门店编号 */
    private String storeNo;
    /** 门店名称 */
    private String storeName;
    /** 经手员工标识 */
    private String employeeId;
    /** 经手员工编号 */
    private String employeeNo;
    /** 经手员工姓名 */
    private String employeeName;
    /** 业务员标识 */
    private String salespersonId;
    /** 业务员姓名 */
    private String salespersonName;
    /** 操作时间 */
    private LocalDateTime operateTime;
    /** 决策结果 */
    private String decisionResult;
    /** 最终结论标记 */
    private String finalFlag;
    /** 通过标志 */
    private String passFlag;
    /** 核准金额 */
    private BigDecimal approvedAmount;
    /** 表现状态(PENDING/NORMAL/OVERDUE/BAD_DEBT) */
    private String outcomeStatus;
    /** 逾期标志 */
    private String overdueFlag;
    /** 坏账标志 */
    private String badDebtFlag;
    /** 非工作时间操作标志 */
    private String offHoursFlag;
    /** 关键字段修改次数 */
    private Integer keyFieldEditCount;
    /** 同批客户标识 */
    private String batchKey;
    /** 来源 */
    private String source;
    /** 备注 */
    private String remark;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
