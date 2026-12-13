package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;

/**
 * 进件征信信息 credit_customer_buro(业务级, 首期mock)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_buro")
public class CreditCustomerBuro extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "id")
    private Long id;

    /**
     * 授信申请ID
     */
    private Long applyId;

    /**
     * 自然人客户ID(冗余)
     */
    private Long customerId;

    /**
     * 证件类型(冗余)
     */
    private String documentType;

    /**
     * 证件号码(冗余)
     */
    @EncryptField
    private String documentNumber;

    /**
     * 客户姓名(冗余)
     */
    private String customerName;

    /**
     * 征信评分
     */
    private Integer buroScore;

    /**
     * MOP逾期状态(Manner of Payment)
     */
    private String mop;

    /**
     * 查询次数
     */
    private Integer queryCount;

    /**
     * 报告编号
     */
    private String reportNo;

    /**
     * 报告原文URL
     */
    private String reportUrl;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}
