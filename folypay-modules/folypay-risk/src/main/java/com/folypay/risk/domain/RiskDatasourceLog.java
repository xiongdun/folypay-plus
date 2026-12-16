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
 * 风险数据源调用日志 risk_datasource_log。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_datasource_log")
public class RiskDatasourceLog extends BaseEntity {

    /** 调用日志ID */
    @TableId(value = "log_id")
    private Long logId;
    /** 决策ID */
    private Long decisionId;
    /** 变量快照ID */
    private Long featureId;
    /** 数据源编码 */
    private String datasourceCode;
    /** 供应商编码 */
    private String providerCode;
    /** 数据源请求编号 */
    private String datasourceRequestId;
    /** 技术尝试序号 */
    private Integer attemptNo;
    /** 授权记录ID */
    private Long authId;
    /** 授权目的 */
    private String authPurpose;
    /** 授权数据范围(JSON) */
    private String authScope;
    /** 授权状态 */
    private String authStatus;
    /** 是否实际发起外部调用(Y/N) */
    private String calledFlag;
    /** 脱敏请求摘要SHA-256 */
    private String requestHash;
    /** 脱敏请求摘要(JSON) */
    private String requestSummary;
    /** 数据业务时点 */
    private LocalDateTime dataEventTime;
    /** 数据可用时点 */
    private LocalDateTime dataAvailableTime;
    /** 响应状态 */
    private String responseStatus;
    /** HTTP状态码 */
    private Integer httpStatus;
    /** 响应SHA-256 */
    private String responseHash;
    /** 加密完整响应URI */
    private String responseUri;
    /** 降级编码 */
    private String degradeCode;
    /** 降级原因 */
    private String degradeReason;
    /** 技术错误码 */
    private String errorCode;
    /** 技术错误信息 */
    private String errorMsg;
    /** 本次实际调用费用 */
    private BigDecimal feeAmount;
    /** 费用币种 */
    private String currency;
    /** 调用开始时间 */
    private LocalDateTime startTime;
    /** 调用结束时间 */
    private LocalDateTime endTime;
    /** 调用耗时(毫秒) */
    private Long costTime;
    /** 备注 */
    private String remark;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
