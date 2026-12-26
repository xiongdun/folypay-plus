package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险策略版本 risk_strategy_version。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_strategy_version")
public class RiskStrategyVersion extends BaseEntity {

    /** 策略版本ID */
    @TableId(value = "strategy_version_id")
    private Long strategyVersionId;
    /** 策略ID */
    private Long strategyId;
    /** 策略版本号 */
    private String versionNo;
    /** 版本状态 */
    private String versionStatus;
    /** 不可变策略DAG及结构化规则定义(JSON) */
    private String definitionJson;
    /** 编译制品URI */
    private String artifactUri;
    /** 编译制品SHA-256哈希 */
    private String artifactHash;
    /** 兼容引擎版本 */
    private String engineVersion;
    /** 变量集ID */
    private Long variableSetId;
    /** 固定变量集版本 */
    private String variableSetVersion;
    /** 静态校验状态 */
    private String staticCheckStatus;
    /** 依赖校验状态 */
    private String dependencyCheckStatus;
    /** 历史样本回归状态 */
    private String regressionStatus;
    /** 回归报告URI */
    private String regressionReportUri;
    /** 回归报告SHA-256哈希 */
    private String regressionReportHash;
    /** 回归差异及批准范围(JSON) */
    private String diffSummary;
    /** 版本变更说明 */
    private String changeSummary;
    /** 首次发布时间 */
    private LocalDateTime publishedTime;
    /** 策略级异常降级路径配置(JSON) */
    private String degradePolicyJson;
    /** 退役时间 */
    private LocalDateTime retiredTime;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
