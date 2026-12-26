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
 * 风险特征事实表 risk_feature_fact。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_feature_fact")
public class RiskFeatureFact extends BaseEntity {

    /** 事实ID */
    @TableId(value = "fact_id")
    private Long factId;
    /** 主体类型 */
    private String subjectType;
    /** 主体哈希(HMAC-SHA256) */
    private String subjectHash;
    /** 事实类型 */
    private String factType;
    /** 事实编码 */
    private String factCode;
    /** 事件发生时间 */
    private LocalDateTime eventTime;
    /** 数据可用时间 */
    private LocalDateTime availableTime;
    /** 来源类型 */
    private String sourceType;
    /** 来源记录ID */
    private String sourceId;
    /** 关联申请ID */
    private Long bizApplyId;
    /** 客户ID */
    private Long customerId;
    /** 金额 */
    private BigDecimal amount;
    /** 计数或权重值 */
    private BigDecimal countValue;
    /** 数值 */
    private BigDecimal valueNumber;
    /** 字符串值 */
    private String valueString;
    /** 扩展值(JSON) */
    private String valueJson;
    /** 币种 */
    private String currency;
    /** 数据版本 */
    private String dataVersion;
    /** 幂等键 */
    private String idempotencyKey;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
