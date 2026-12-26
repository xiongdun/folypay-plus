package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险关系网络节点 risk_relation_node。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_relation_node")
public class RiskRelationNode extends BaseEntity {

    @TableId(value = "node_id")
    private Long nodeId;

    /** 节点类型(CUSTOMER DEVICE PHONE IDENTITY ADDRESS BANK_ACCOUNT CONTACT STORE) */
    private String nodeType;

    /** 节点哈希值 */
    private String nodeHash;

    private LocalDateTime firstSeenTime;

    private LocalDateTime lastSeenTime;

    /** 风险标记(Y/N) */
    private String riskFlag;

    private String riskLevel;

    /** 引用来源数 */
    private Integer sourceCount;

    private String remark;

    @TableLogic
    private String delFlag;
}
