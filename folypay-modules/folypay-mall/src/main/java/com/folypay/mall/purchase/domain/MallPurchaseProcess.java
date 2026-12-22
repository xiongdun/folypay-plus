package com.folypay.mall.purchase.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 线上线下销售流程实例 mall_purchase_process。
 * 仅保存销售主线和关联，不保存授信、收款、放款等资金真相。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_purchase_process")
public class MallPurchaseProcess extends BaseEntity {

    /** 销售流程ID */
    @TableId(value = "process_id")
    private Long processId;
    /** 对外唯一流程编号 */
    private String processNo;
    /** 真实客户账号ID */
    private Long customerUserId;
    /** 入口: APPOINTMENT_VISIT/BUY_IN_STORE */
    private String entryType;
    /** 来源渠道 */
    private String sourceChannel;
    /** 目标门店ID */
    private Long targetStoreId;
    /** 意向商品ID */
    private Long targetGoodsId;
    /** 意向付款方式,非订单付款方式 */
    private String intendedPayType;
    /** 建单幂等请求号 */
    private String createRequestId;
    /** 建单请求内容摘要 */
    private String createRequestHash;
    /** ACTIVE/WON/CLOSED */
    private String lifecycleStatus;
    /** INTENT/AT_STORE/IN_TRADE/EXCEPTION */
    private String currentStage;
    /** 当前到店记录ID */
    private Long visitId;
    /** 实际到店门店ID */
    private Long arrivedStoreId;
    /** 到店核验时间 */
    private LocalDateTime arrivedAt;
    /** 到店核验方式 */
    private String arrivalMethod;
    /** 核验到店员工ID */
    private Long verifiedByEmployeeId;
    /** 当前经办员工ID */
    private Long currentEmployeeId;
    /** 待处理异常编码 */
    private String exceptionCode;
    /** 关闭原因 */
    private String closedReason;
    /** 成交订单ID */
    private Long wonOrderId;
    /** 乐观锁版本 */
    @Version
    private Integer version;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
