package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.credit.domain.CreditCustomerBuro;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 进件征信信息视图对象 credit_customer_buro
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerBuro.class)
public class CreditCustomerBuroVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long applyId;
    private Long customerId;
    private String documentType;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String documentNumber;

    @Sensitive(strategy = SensitiveStrategy.CHINESE_NAME, perms = "credit:customer:sensitive")
    private String customerName;

    private Integer buroScore;
    private String mop;
    private Integer queryCount;
    private String reportNo;
    private String reportUrl;
    private LocalDateTime createTime;

}
