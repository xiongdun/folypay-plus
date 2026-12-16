package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskVariableVersion;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险变量版本业务对象 risk_variable_version。
 */
@Data
@AutoMapper(target = RiskVariableVersion.class, reverseConvertGenerate = false)
public class RiskVariableVersionBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变量版本ID */
    @NotNull(message = "变量版本ID不能为空", groups = EditGroup.class)
    private Long variableVersionId;
    /** 变量ID */
    @NotNull(message = "变量ID不能为空", groups = {AddGroup.class, EditGroup.class})
    private Long variableId;
    /** 变量版本号；为空时按现有最大数字版本自动递增 */
    private String versionNo;
    /** 来源类型 */
    @NotBlank(message = "来源类型不能为空", groups = {AddGroup.class, EditGroup.class})
    private String sourceType;
    /** 来源编码 */
    @NotBlank(message = "来源编码不能为空", groups = {AddGroup.class, EditGroup.class})
    private String sourceCode;
    /** 数据类型 */
    @NotBlank(message = "数据类型不能为空", groups = {AddGroup.class, EditGroup.class})
    private String dataType;
    /** 数值总精度 */
    private Integer numericPrecision;
    /** 数值小数位 */
    private Integer numericScale;
    /** 受约束的计算口径(JSON) */
    private String calcLogic;
    /** 统计窗口类型 */
    @NotBlank(message = "统计窗口类型不能为空", groups = {AddGroup.class, EditGroup.class})
    private String windowType;
    /** 统计窗口长度 */
    private Integer windowValue;
    /** 窗口单位 */
    @NotBlank(message = "窗口单位不能为空", groups = {AddGroup.class, EditGroup.class})
    private String windowUnit;
    /** 计算引擎版本 */
    @NotBlank(message = "计算引擎版本不能为空", groups = {AddGroup.class, EditGroup.class})
    private String engineVersion;
    /** 在线实现哈希 */
    private String onlineImplHash;
    /** 离线实现哈希 */
    private String offlineImplHash;
    /** 离在线允许误差 */
    private BigDecimal consistencyTolerance;
    /** 空值率护栏 */
    private BigDecimal nullRateThreshold;
    /** 数据新鲜度护栏(毫秒) */
    private Long freshnessThresholdMs;
    /** 分布漂移护栏 */
    private BigDecimal driftThreshold;
    /** 批准的缺失路径 */
    private String missingPolicy;
    /** 批准的缺失默认值 */
    private String defaultValue;
    /** 版本状态 */
    private String versionStatus;
    /** 验证状态 */
    private String validationStatus;
    /** 验证报告(JSON) */
    private String validationReport;
    /** 生效时间 */
    private LocalDateTime effectiveTime;
    /** 失效时间 */
    private LocalDateTime expireTime;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
