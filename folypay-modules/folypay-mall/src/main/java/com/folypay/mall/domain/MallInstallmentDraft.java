package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 客户分步草稿表 mall_installment_draft
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_installment_draft")
public class MallInstallmentDraft extends BaseEntity {

    /** 草稿ID */
    @TableId(value = "draft_id")
    private Long draftId;

    /** 商城订单ID */
    private Long orderId;

    /** 下单客户账号ID */
    private Long userId;

    /** 草稿分步(PERSONAL/CONTACTS/BANK/DOCUMENTS/CONSENTS) */
    private String section;

    /** 分步JSON内容,由MyBatis字段加密处理器加密存储 */
    @EncryptField
    private String content;

    /** 乐观锁版本 */
    @Version
    private Integer version;

    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
