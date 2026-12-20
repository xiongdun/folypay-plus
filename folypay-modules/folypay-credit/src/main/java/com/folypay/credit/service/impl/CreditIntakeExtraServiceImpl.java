package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.ContactInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.FinanceInfo;
import com.folypay.credit.api.domain.apply.GuarantorInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditCustomerContact;
import com.folypay.credit.domain.CreditCustomerFinance;
import com.folypay.credit.domain.CreditCustomerGuarantor;
import com.folypay.credit.domain.CreditCustomerVerification;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.enums.ConsentMethodEnum;
import com.folypay.credit.enums.FinanceTypeEnum;
import com.folypay.credit.enums.GuarantorConsentStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditCustomerContactMapper;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.mapper.CreditCustomerGuarantorMapper;
import com.folypay.credit.mapper.CreditCustomerVerificationMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.service.ICreditConsentService;
import com.folypay.credit.service.ICreditIntakeExtraService;
import com.folypay.credit.service.ICustomerInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 进件受理扩展 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@Service
public class CreditIntakeExtraServiceImpl implements ICreditIntakeExtraService {

    /** 担保人本人授权的授权类型 */
    public static final String GUARANTOR_CONSENT_TYPE = "GUARANTOR_AUTHORIZATION";

    private final ICreditConsentService consentService;
    private final ICustomerInfoService customerInfoService;
    private final CreditApplyMapper applyMapper;
    private final CustomerInfoMapper customerInfoMapper;
    private final CreditCustomerContactMapper contactMapper;
    private final CreditCustomerGuarantorMapper guarantorMapper;
    private final CreditCustomerFinanceMapper financeMapper;
    private final CreditCustomerVerificationMapper verificationMapper;

    /**
     * save extras
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveExtras(RemoteApplyMessage message, Long applyId, Long customerId) {
        CustomerBasicInfo basic = message.getCustomerInfo();
        // 授权先落库, 担保人授权状态需要引用授权记录
        consentService.saveConsents(message.getConsents(), applyId, customerId, basic);
        saveContacts(message.getContacts(), applyId, customerId, basic);
        saveGuarantors(message.getGuarantors(), applyId, customerId, basic);
        saveFinances(message.getFinances(), applyId, customerId, basic);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void replaceExtras(RemoteApplyMessage message, Long applyId, Long customerId) {
        consentService.deleteByApplyId(applyId);
        contactMapper.delete(Wrappers.lambdaQuery(CreditCustomerContact.class)
            .eq(CreditCustomerContact::getApplyId, applyId));
        guarantorMapper.delete(Wrappers.lambdaQuery(CreditCustomerGuarantor.class)
            .eq(CreditCustomerGuarantor::getApplyId, applyId));
        financeMapper.delete(Wrappers.lambdaQuery(CreditCustomerFinance.class)
            .eq(CreditCustomerFinance::getApplyId, applyId));
        saveExtras(message, applyId, customerId);
    }

    /**
     * calculate debt to income ratio
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    public BigDecimal calculateDebtToIncomeRatio(Long applyId) {
        List<CreditCustomerFinance> list = financeMapper.lambda()
            .eq(CreditCustomerFinance::getApplyId, applyId)
            .list();
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal obligation = BigDecimal.ZERO;
        for (CreditCustomerFinance item : list) {
            BigDecimal amount = item.getAmount() == null ? BigDecimal.ZERO : item.getAmount();
            if (FinanceTypeEnum.OBLIGATION.getCode().equals(item.getFinanceType())) {
                obligation = obligation.add(amount);
            } else if (FinanceTypeEnum.INCOME.getCode().equals(item.getFinanceType())) {
                income = income.add(amount);
            }
        }
        if (income.signum() == 0) {
            return null;
        }
        return obligation.divide(income, 4, RoundingMode.HALF_UP);
    }

    /**
     * save verification
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    public void saveVerification(Long applyId, String checkType, String result, BigDecimal score, String source,
                                 String rawResponse) {
        CreditApply apply = applyMapper.selectById(applyId);
        if (apply == null) {
            throw new IllegalArgumentException("授信申请不存在:" + applyId);
        }
        CustomerInfo customerInfo = customerInfoMapper.selectById(apply.getCustomerId());
        CreditCustomerVerification entity = new CreditCustomerVerification();
        entity.setApplyId(applyId);
        entity.setCustomerId(apply.getCustomerId());
        if (customerInfo != null) {
            entity.setDocumentType(customerInfo.getDocumentType());
            entity.setDocumentNumber(customerInfo.getDocumentNumber());
            entity.setCustomerName(customerInfo.getCustomerName());
        }
        entity.setCheckType(checkType);
        entity.setResult(result);
        entity.setScore(score);
        entity.setSource(source);
        entity.setRawResponse(rawResponse);
        entity.setCheckedTime(LocalDateTime.now());
        verificationMapper.insert(entity);
    }

    private void saveContacts(List<ContactInfo> contacts, Long applyId, Long customerId, CustomerBasicInfo basic) {
        if (contacts == null) {
            return;
        }
        for (ContactInfo item : contacts) {
            CreditCustomerContact entity = new CreditCustomerContact();
            entity.setApplyId(applyId);
            entity.setCustomerId(customerId);
            entity.setDocumentType(basic.getDocumentType());
            entity.setDocumentNumber(basic.getDocumentNumber());
            entity.setCustomerName(basic.getCustomerName());
            entity.setContactRole(item.getContactRole());
            entity.setFirstName(item.getFirstName());
            entity.setPaternalSurname(item.getPaternalSurname());
            entity.setMaternalSurname(item.getMaternalSurname());
            entity.setRelationship(item.getRelationship());
            entity.setMobile(item.getMobile());
            entity.setAlternatePhone(item.getAlternatePhone());
            entity.setYearsKnown(item.getYearsKnown());
            entity.setInformedFlag(Boolean.TRUE.equals(item.getInformed()) ? "1" : "0");
            entity.setExistingCustomerFlag(isExistingCustomer(item.getMobile()) ? "1" : "0");
            entity.setMaritalRegime(item.getMaritalRegime());
            contactMapper.insert(entity);
        }
    }

    private void saveGuarantors(List<GuarantorInfo> guarantors, Long applyId, Long customerId, CustomerBasicInfo basic) {
        if (guarantors == null) {
            return;
        }
        for (GuarantorInfo item : guarantors) {
            // 担保人纳入自然人主档: 按证件号码复用或新建
            CustomerBasicInfo guarantorBasic = new CustomerBasicInfo();
            guarantorBasic.setDocumentType(item.getDocumentType());
            guarantorBasic.setDocumentNumber(item.getDocumentNumber());
            guarantorBasic.setCustomerName(item.getCustomerName());
            guarantorBasic.setMobile(item.getMobile());
            CustomerInfo guarantorInfo = customerInfoService.reuseOrCreate(guarantorBasic);

            CreditCustomerGuarantor entity = new CreditCustomerGuarantor();
            entity.setApplyId(applyId);
            entity.setCustomerId(customerId);
            entity.setDocumentType(basic.getDocumentType());
            entity.setDocumentNumber(basic.getDocumentNumber());
            entity.setCustomerName(basic.getCustomerName());
            entity.setGuarantorRole(item.getGuarantorRole());
            entity.setGuarantorCustomerId(guarantorInfo.getCustomerId());
            entity.setGuarantorDocumentType(item.getDocumentType());
            entity.setGuarantorDocumentNumber(item.getDocumentNumber());
            entity.setGuarantorCustomerName(item.getCustomerName());
            entity.setRelationship(item.getRelationship());
            entity.setGuarantorMobile(item.getMobile());
            entity.setMonthlyIncome(item.getMonthlyIncome());
            if (StringUtils.isBlank(item.getConsentEvidence())) {
                entity.setConsentStatus(GuarantorConsentStatusEnum.PENDING.getCode());
            } else {
                ConsentInfo consent = new ConsentInfo();
                consent.setConsentType(GUARANTOR_CONSENT_TYPE);
                consent.setConsentMethod(ConsentMethodEnum.EXPRESS_WRITTEN.getCode());
                consent.setEvidence(item.getConsentEvidence());
                CreditCustomerConsent saved = consentService
                    .saveConsents(List.of(consent), applyId, customerId, basic).get(0);
                entity.setConsentStatus(GuarantorConsentStatusEnum.AUTHORIZED.getCode());
                entity.setConsentId(saved.getId());
            }
            guarantorMapper.insert(entity);
        }
    }

    private void saveFinances(List<FinanceInfo> finances, Long applyId, Long customerId, CustomerBasicInfo basic) {
        if (finances == null) {
            return;
        }
        for (FinanceInfo item : finances) {
            CreditCustomerFinance entity = new CreditCustomerFinance();
            entity.setApplyId(applyId);
            entity.setCustomerId(customerId);
            entity.setDocumentType(basic.getDocumentType());
            entity.setDocumentNumber(basic.getDocumentNumber());
            entity.setCustomerName(basic.getCustomerName());
            entity.setFinanceType(item.getFinanceType());
            entity.setCategory(item.getCategory());
            entity.setAmount(item.getAmount());
            entity.setFrequency(item.getFrequency());
            entity.setInstitution(item.getInstitution());
            entity.setBalance(item.getBalance());
            entity.setRemainingTerm(item.getRemainingTerm());
            entity.setProofType(item.getProofType());
            financeMapper.insert(entity);
        }
    }

    /**
     * 按手机号判断联系人是否为本平台存量客户
     */
    private boolean isExistingCustomer(String mobile) {
        if (StringUtils.isBlank(mobile)) {
            return false;
        }
        return customerInfoMapper.lambda()
            .eq(CustomerInfo::getMobile, mobile)
            .exists();
    }

}
