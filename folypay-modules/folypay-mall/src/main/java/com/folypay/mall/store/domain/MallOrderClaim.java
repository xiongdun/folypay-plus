package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 门店代客订单认领事实，一单最多一条。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_order_claim")
public class MallOrderClaim extends BaseEntity {
    @TableId(value = "claim_id")
    private Long claimId;
    private Long orderId;
    private Long storeId;
    private String phoneHash;
    private Long claimedUserId;
    private String claimRequestId;
    private String status;
}
