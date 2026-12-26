package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险名单记录 risk_list_entry。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_list_entry")
public class RiskListEntry extends BaseEntity {

    /** 名单记录ID */
    @TableId(value = "entry_id")
    private Long entryId;
    /** 名单类型(BLACK/WHITE/GRAY) */
    private String listType;
    /** 对象类型 */
    private String subjectType;
    /** 加密对象值 */
    @EncryptField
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
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
