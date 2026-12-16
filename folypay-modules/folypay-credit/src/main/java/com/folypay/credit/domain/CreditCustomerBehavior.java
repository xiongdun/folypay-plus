package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 进件行为数据摘要 credit_customer_behavior(通讯录/已装应用/位置轨迹/通话记录, 业务级, 1:N)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_behavior")
public class CreditCustomerBehavior extends BaseEntity {

    @TableId(value = "id")
    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    @EncryptField
    private String documentNumber;

    private String customerName;

    /** 数据类型(CONTACT_BOOK INSTALLED_APPS LOCATION_HISTORY CALL_LOG) */
    private String behaviorType;

    private Integer recordCount;

    /** 加密文件地址(OSS) */
    private String fileUrl;

    /** 加密文件存储键(OSS对象键,删除文件时使用) */
    private String fileKey;

    /** 文件哈希(SHA-256) */
    private String fileHash;

    /** 加密文件大小(字节) */
    private Long fileSize;

    /** 授权记录ID */
    private Long consentId;

    private String source;

    private String remark;

    @TableLogic
    private String delFlag;

}
