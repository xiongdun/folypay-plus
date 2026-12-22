package com.folypay.mall.purchase.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 按商品范围选择并保留版本的履约配置。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_fulfillment_profile")
public class MallFulfillmentProfile extends BaseEntity {

    @TableId(value = "profile_id")
    private Long profileId;
    private String profileCode;
    private String profileType;
    private String scopeType;
    private Long scopeId;
    private Integer version;
    private String status;
    private String requirementsJson;
}
