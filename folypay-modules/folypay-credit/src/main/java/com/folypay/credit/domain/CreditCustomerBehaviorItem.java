package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 进件行为数据哈希索引 credit_customer_behavior_item(不存明文)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_behavior_item")
public class CreditCustomerBehaviorItem extends BaseEntity {

    @TableId(value = "id")
    private Long id;

    /** 行为数据摘要ID */
    private Long behaviorId;

    private Long applyId;

    private Long customerId;

    /** 哈希对象类型(PHONE PACKAGE LOCATION_GRID) */
    private String hashType;

    /** 哈希值(HMAC-SHA256,十六进制) */
    private String hashValue;

    /** 计算哈希所用密钥的版本 */
    private String keyVersion;

    private String remark;

    @TableLogic
    private String delFlag;

}
