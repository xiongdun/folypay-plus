package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 结构化申请行为事件 credit_behavior_event(业务级)。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_behavior_event")
public class CreditBehaviorEvent extends BaseEntity {

    @TableId(value = "event_id")
    private Long eventId;

    /** 事件编号(幂等键) */
    private String eventNo;

    /** 批次号 */
    private String batchNo;

    private Long applyId;

    private Long customerId;

    private String sessionId;

    /** 事件类型 */
    private String eventType;

    private String pageCode;

    private String fieldCode;

    /** 客户端事件发生时间 */
    private LocalDateTime eventTime;

    /** 服务端接收时间 */
    private LocalDateTime receivedTime;

    /** 客户端原始时间 */
    private LocalDateTime clientTime;

    /** 设备标识哈希 */
    private String deviceIdHash;

    /** IP哈希 */
    private String ipHash;

    /** 脱敏事件属性(JSON) */
    private String attributesJson;

    private Long consentId;

    /** 来源平台(ANDROID IOS H5) */
    private String sourcePlatform;

    /** 采集SDK版本 */
    private String sdkVersion;

    private String remark;

    @TableLogic
    private String delFlag;
}
