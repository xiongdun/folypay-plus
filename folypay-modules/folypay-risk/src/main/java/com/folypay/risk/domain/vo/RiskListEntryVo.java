package com.folypay.risk.domain.vo;

import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.risk.domain.RiskListEntry;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险名单记录视图对象 risk_list_entry。
 */
@Data
@AutoMapper(target = RiskListEntry.class)
public class RiskListEntryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 名单记录ID */
    private Long entryId;
    /** 名单类型(BLACK/WHITE/GRAY) */
    private String listType;
    /** 对象类型 */
    private String subjectType;
    /** 加密对象值 */
    @Sensitive(strategy = SensitiveStrategy.STRING_MASK, perms = "risk:list:sensitive")
    private String subjectValue;
    /** 对象检索哈希 */
    private String subjectHash;
    /** 来源类型 */
    private String sourceType;
    /** 来源编码 */
    private String sourceCode;
    /** 来源记录ID */
    private String sourceRecordId;
    /** 名单原因码 */
    private String reasonCode;
    /** 名单原因说明 */
    private String reason;
    /** 名单数据版本 */
    private String listVersion;
    /** 绑定策略动作 */
    private String strategyAction;
    /** 生效时间 */
    private LocalDateTime effectiveTime;
    /** 失效时间 */
    private LocalDateTime expireTime;
    /** 记录状态 */
    private String entryStatus;
    /** 名单分级(PERMANENT/OBSERVATION/CHALLENGE/WHITELIST) */
    private String listCategory;
    /** 申诉状态(NONE/PENDING/APPROVED/REJECTED) */
    private String appealStatus;
    /** 关联名单命中事实ID */
    private Long evidenceFactId;
    /** 是否要求审批(Y/N) */
    private String reviewRequiredFlag;
    /** 备注 */
    private String remark;
    /** 创建部门 */
    private Long createDept;
    /** 创建者 */
    private Long createBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新者 */
    private Long updateBy;
    /** 更新时间 */
    private LocalDateTime updateTime;
}
