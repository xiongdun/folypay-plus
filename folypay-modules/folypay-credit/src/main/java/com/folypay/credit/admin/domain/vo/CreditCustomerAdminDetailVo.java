package com.folypay.credit.admin.domain.vo;

import com.folypay.credit.domain.vo.CreditCustomerAddressVo;
import com.folypay.credit.domain.vo.CreditCustomerBankVo;
import com.folypay.credit.domain.vo.CreditCustomerBuroVo;
import com.folypay.credit.domain.vo.CreditCustomerConsentVo;
import com.folypay.credit.domain.vo.CreditCustomerContactVo;
import com.folypay.credit.domain.vo.CreditCustomerDeviceVo;
import com.folypay.credit.domain.vo.CreditCustomerDocumentVo;
import com.folypay.credit.domain.vo.CreditCustomerEmploymentVo;
import com.folypay.credit.domain.vo.CreditCustomerFinanceVo;
import com.folypay.credit.domain.vo.CreditCustomerGuarantorVo;
import com.folypay.credit.domain.vo.CreditCustomerVerificationVo;
import com.folypay.credit.domain.vo.CreditCustomerVo;
import com.folypay.credit.domain.vo.CustomerInfoVo;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 客户全景只读视图：稳定主档 + 当前申请时点快照 + 该次申请的分区明细。
 * 原始影像 URL 与验证原始响应不在此普通视图中返回。
 */
@Data
public class CreditCustomerAdminDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private CustomerInfoVo master;

    private CreditCustomerVo snapshot;

    private List<CreditCustomerAddressVo> addresses = new ArrayList<>();

    private List<CreditCustomerEmploymentVo> employments = new ArrayList<>();

    private List<CreditCustomerBankVo> banks = new ArrayList<>();

    private List<CreditCustomerContactVo> contacts = new ArrayList<>();

    private List<CreditCustomerGuarantorVo> guarantors = new ArrayList<>();

    private List<CreditCustomerConsentVo> consents = new ArrayList<>();

    private List<CreditCustomerVerificationVo> verifications = new ArrayList<>();

    private List<CreditCustomerFinanceVo> finances = new ArrayList<>();

    private List<CreditCustomerBuroVo> buros = new ArrayList<>();

    private List<CreditCustomerDocumentVo> documents = new ArrayList<>();

    private List<CreditCustomerDeviceVo> devices = new ArrayList<>();
}
