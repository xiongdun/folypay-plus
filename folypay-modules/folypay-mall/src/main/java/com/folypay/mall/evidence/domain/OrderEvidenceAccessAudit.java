package com.folypay.mall.evidence.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 订单影像目录查询与预览地址签发审计，成功与被拒绝访问均独立留痕。 */
@Data
@TableName("order_evidence_access_audit")
public class OrderEvidenceAccessAudit {

    @TableId(value = "audit_id")
    private Long auditId;

    /** STORE门店员工 ADMIN后台用户。 */
    private String actorType;

    private Long actorId;

    private Long storeId;

    private String orderNo;

    private String category;

    private String evidenceCode;

    /** LIST目录查询 PREVIEW预览地址签发。 */
    private String action;

    /** Y允许 N拒绝。 */
    private String allowed;

    private String reason;

    private String requestId;

    private LocalDateTime createTime;
}
