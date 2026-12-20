package com.folypay.credit.admin.domain.vo;

import com.folypay.credit.domain.vo.CreditCustomerDocumentVo;
import com.folypay.credit.domain.vo.CreditCustomerVerificationVo;
import com.folypay.credit.domain.vo.CreditCustomerVo;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 客户敏感详情：独立权限访问并写访问审计。
 */
@Data
public class CreditCustomerSensitiveVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private CreditCustomerVo snapshot;

    private List<CreditCustomerDocumentVo> documents = new ArrayList<>();

    private List<CreditCustomerVerificationVo> verifications = new ArrayList<>();
}
