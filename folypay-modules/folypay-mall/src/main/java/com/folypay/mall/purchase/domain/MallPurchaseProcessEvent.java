package com.folypay.mall.purchase.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 销售流程只增不改时间线,不作为资金或交付余额的真相。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_purchase_process_event")
public class MallPurchaseProcessEvent extends BaseEntity {

    /** 事件ID */
    @TableId(value = "event_id")
    private Long eventId;
    /** 流程ID */
    private Long processId;
    /** 流程内幂等键 */
    private String eventKey;
    /** 事件类型 */
    private String eventType;
    /** 变更前阶段 */
    private String fromStage;
    /** 变更后阶段 */
    private String toStage;
    /** 变更前生命周期 */
    private String fromStatus;
    /** 变更后生命周期 */
    private String toStatus;
    /** 操作方类型 */
    private String actorType;
    /** 操作方ID */
    private Long actorId;
    /** 证据类型 */
    private String evidenceType;
    /** 关联业务或证据标识 */
    private String evidenceId;
    /** 补充信息JSON */
    private String detailJson;
    /** 发生时间 */
    private LocalDateTime occurredAt;
}
