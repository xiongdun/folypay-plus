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
 * 外部数据结果缓存表 risk_external_cache。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_external_cache")
public class RiskExternalCache extends BaseEntity {

    /** 缓存ID */
    @TableId(value = "cache_id")
    private Long cacheId;
    /** 数据源编码 */
    private String datasourceCode;
    /** 主体类型 */
    private String subjectType;
    /** 主体哈希 */
    private String subjectHash;
    /** 缓存键 */
    private String cacheKey;
    /** 数据版本 */
    private String dataVersion;
    /** 响应状态(SUCCESS/TIMEOUT/FAILED) */
    private String responseStatus;
    /** 响应报文(JSON,敏感字段加密) */
    private String responseJson;
    /** 响应SHA-256 */
    private String responseHash;
    /** 获取时间 */
    private LocalDateTime fetchedTime;
    /** 缓存失效时间 */
    private LocalDateTime expireTime;
    /** 本次调用成本 */
    private BigDecimal costAmount;
    /** 备注(记录缓存复用次数等) */
    private String remark;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
