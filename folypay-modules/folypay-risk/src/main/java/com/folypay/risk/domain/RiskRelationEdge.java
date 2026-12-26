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
 * 风险关系网络边 risk_relation_edge。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_relation_edge")
public class RiskRelationEdge extends BaseEntity {

    @TableId(value = "edge_id")
    private Long edgeId;

    private Long sourceNodeId;

    private Long targetNodeId;

    /** 关系类型(SHARED_DEVICE SHARED_PHONE SHARED_ADDRESS CONTACT BANK_ACCOUNT STORE_VISIT 等) */
    private String relationType;

    private BigDecimal weight;

    private LocalDateTime firstSeenTime;

    private LocalDateTime lastSeenTime;

    private Long sourceApplyId;

    private Long sourceDecisionId;

    private String sourceType;

    /** 来源引用(按来源去重追加，保留历史来源追溯) */
    private String evidenceRef;

    private String remark;

    @TableLogic
    private String delFlag;
}
