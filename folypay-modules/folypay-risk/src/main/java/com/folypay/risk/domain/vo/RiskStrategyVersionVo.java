package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskStrategyVersion;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险策略版本视图对象。
 */
@Data
@AutoMapper(target = RiskStrategyVersion.class)
public class RiskStrategyVersionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 策略版本ID */
    private Long strategyVersionId;
    /** 策略ID */
    private Long strategyId;
    /** 版本号 */
    private String versionNo;
    /** 版本状态 */
    private String versionStatus;
    /** 策略定义(JSON) */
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
    /** 策略级异常降级路径配置(JSON) */
    private String degradePolicyJson;
    /** 版本变更说明 */
    private String changeSummary;
    /** 首次发布时间 */
    private LocalDateTime publishedTime;
    /** 退役时间 */
    private LocalDateTime retiredTime;
    /** 备注 */
    private String remark;
    /** 创建者 */
    private Long createBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新者 */
    private Long updateBy;
    /** 更新时间 */
    private LocalDateTime updateTime;
}
