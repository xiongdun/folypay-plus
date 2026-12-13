package org.dromara.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.encrypt.annotation.EncryptField;
import org.dromara.common.mybatis.core.domain.BaseEntity;

/**
 * 进件银行账户 credit_customer_bank(业务级, 1:N)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_bank")
public class CreditCustomerBank extends BaseEntity {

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
     * CLABE银行标准账号(18位)
     */
    @EncryptField
    private String clabe;

    /**
     * 银行代码
     */
    private String bankCode;

    /**
     * 银行名称
     */
    private String bankName;

    /**
     * 账户类型
     */
    private String accountType;

    /**
     * 借记卡号
     */
    @EncryptField
    private String debitCardNo;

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
