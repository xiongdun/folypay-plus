package com.folypay.credit.admin.domain.vo;

import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 客户运营列表最小字段。列表只保留展示必需信息，不返回影像、银行账号或完整报文。
 */
@Data
public class CreditCustomerListItemVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String customerNo;

    @Sensitive(strategy = SensitiveStrategy.CHINESE_NAME, perms = "credit:customer:sensitive")
    private String customerName;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String curp;

    @Sensitive(strategy = SensitiveStrategy.PHONE, perms = "credit:customer:sensitive")
    private String mobile;

    private String processStatus;

    private String bizStatus;

    private String registerChannel;

    private String kycLevel;

    private LocalDateTime createTime;
}
