package com.folypay.credit.api.domain.apply;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 进件银行账户信息
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class BankInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * CLABE银行标准账号(18位)
     */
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
     * 账户类型(debito借记 nomina工资户)
     */
    private String accountType;

    /**
     * 借记卡号
     */
    private String debitCardNo;

}
