package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 门店与员工内部勾结风险预警 risk_insider_alert，保留对比指标、样本清单与复核轨迹。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_insider_alert")
public class RiskInsiderAlert extends BaseEntity {

    /** 预警ID */
    @TableId("alert_id")
    private Long alertId;
    /** 预警编号 */
    private String alertNo;
    /** 预警类型 */
    private String alertType;
    /** 监测对象类型(EMPLOYEE/STORE/SALESPERSON) */
    private String subjectType;
    /** 监测对象内部标识 */
    private String subjectKey;
    /** 监测对象脱敏哈希 */
    private String subjectRefHash;
    /** 门店引用哈希 */
    private String storeRefHash;
    /** 员工引用哈希 */
    private String employeeRefHash;
    /** 预警等级 */
    private String alertLevel;
    /** 预警状态(OPEN/CLOSED) */
    private String alertStatus;
    /** 复核状态(PENDING/CLAIMED/CONFIRMED/DISMISSED) */
    private String reviewStatus;
    /** 认领或复核人ID */
    private Long assigneeId;
    /** 认领或复核人姓名 */
    private String assigneeName;
    /** 统计窗口开始 */
    private LocalDateTime windowStartTime;
    /** 统计窗口结束 */
    private LocalDateTime windowEndTime;
    /** 经手申请数 */
    private Integer handledCount;
    /** 通过申请数 */
    private Integer passCount;
    /** 坏账申请数 */
    private Integer badDebtCount;
    /** 通过率 */
    private BigDecimal passRate;
    /** 坏账率 */
    private BigDecimal badDebtRate;
    /** 同岗通过率均值 */
    private BigDecimal peerPassRate;
    /** 同岗坏账率均值 */
    private BigDecimal peerBadDebtRate;
    /** 通过率偏离 */
    private BigDecimal passRateDeviation;
    /** 坏账率偏离 */
    private BigDecimal badDebtRateDeviation;
    /** 近7天非工作时间操作数 */
    @TableField("off_hours_count_7d")
    private Integer offHoursCount7d;
    /** 客户或同批集中度 */
    private BigDecimal customerConcentrationRatio;
    /** 关键字段修改次数 */
    private Integer keyFieldEditCount;
    /** 对比指标JSON */
    @EncryptField
    private String comparisonMetrics;
    /** 证据及样本清单JSON */
    @EncryptField
    private String evidenceData;
    /** 首次发现时间 */
    private LocalDateTime firstDetectedTime;
    /** 最近发现时间 */
    private LocalDateTime lastDetectedTime;
    /** 领取时间 */
    private LocalDateTime claimTime;
    /** 复核时间 */
    private LocalDateTime reviewTime;
    /** 关闭时间 */
    private LocalDateTime closedTime;
    /** 复核结论(CONFIRMED/DISMISSED) */
    private String reviewResult;
    /** 复核意见 */
    private String reviewOpinion;
    /** 乐观锁 */
    @Version
    private Integer version;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
