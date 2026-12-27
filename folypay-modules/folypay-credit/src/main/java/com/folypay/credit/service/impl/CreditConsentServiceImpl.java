package com.folypay.credit.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.enums.ConsentMethodEnum;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.service.ICreditConsentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 进件授权记录 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@Service
public class CreditConsentServiceImpl implements ICreditConsentService {

    private final CreditCustomerConsentMapper consentMapper;
    private final CreditBehaviorProperties behaviorProperties;

    /**
     * save consents
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    public List<CreditCustomerConsent> saveConsents(List<ConsentInfo> consents, Long applyId, Long customerId,
                                                    CustomerBasicInfo basic) {
        List<CreditCustomerConsent> saved = new ArrayList<>();
        if (consents == null) {
            return saved;
        }
        for (ConsentInfo item : consents) {
            if (ConsentMethodEnum.of(item.getConsentMethod()) == null) {
                throw new ServiceException("授权方式不合法:" + item.getConsentMethod());
            }
            CreditCustomerConsent entity = new CreditCustomerConsent();
            entity.setApplyId(applyId);
            entity.setCustomerId(customerId);
            entity.setDocumentType(basic.getDocumentType());
            entity.setDocumentNumber(basic.getDocumentNumber());
            entity.setCustomerName(basic.getCustomerName());
            entity.setConsentType(item.getConsentType());
            entity.setNoticeVersion(item.getNoticeVersion());
            entity.setConsentMethod(item.getConsentMethod());
            entity.setEvidence(item.getEvidence());
            entity.setConsentTime(item.getConsentTime() != null ? item.getConsentTime() : LocalDateTime.now());
            entity.setIp(item.getIp());
            entity.setDeviceId(item.getDeviceId());
            consentMapper.insert(entity);
            saved.add(entity);
        }
        return saved;
    }

    /**
     * revoke consent
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revokeConsent(Long consentId) {
        CreditCustomerConsent consent = consentMapper.selectById(consentId);
        if (consent == null) {
            throw new ServiceException("授权记录不存在");
        }
        if (consent.getRevokedTime() == null) {
            consent.setRevokedTime(LocalDateTime.now());
            consentMapper.updateById(consent);
        }
    }

    @Override
    public void deleteByApplyId(Long applyId) {
        consentMapper.delete(Wrappers.lambdaQuery(CreditCustomerConsent.class)
            .eq(CreditCustomerConsent::getApplyId, applyId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revokeActiveConsents(Long applyId, String consentType) {
        List<CreditCustomerConsent> active = consentMapper.lambda()
            .eq(CreditCustomerConsent::getApplyId, applyId)
            .eq(CreditCustomerConsent::getConsentType, consentType)
            .isNull(CreditCustomerConsent::getRevokedTime).list();
        if (active == null || active.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (CreditCustomerConsent consent : active) {
            consent.setRevokedTime(now);
            consentMapper.updateById(consent);
        }
    }

    @Override
    public CreditCustomerConsent requireActiveValidConsent(Long applyId, String consentType) {
        if (applyId == null || StringUtils.isBlank(consentType)) {
            throw new ServiceException("授权申请或授权类型不能为空");
        }
        List<CreditCustomerConsent> active = consentMapper.lambda()
            .eq(CreditCustomerConsent::getApplyId, applyId)
            .eq(CreditCustomerConsent::getConsentType, consentType)
            .isNull(CreditCustomerConsent::getRevokedTime)
            .orderByDesc(CreditCustomerConsent::getId).list();
        if (active == null || active.isEmpty()) {
            throw new ServiceException("授权记录不存在或已撤回");
        }
        ServiceException lastError = null;
        for (CreditCustomerConsent consent : active) {
            try {
                return requireValidConsent(consent.getId(), applyId, consentType);
            } catch (ServiceException exception) {
                lastError = exception;
            }
        }
        throw lastError == null ? new ServiceException("授权记录无效") : lastError;
    }

    /**
     * require valid consent
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    public CreditCustomerConsent requireValidConsent(Long consentId, Long applyId, String consentType) {
        CreditCustomerConsent consent = consentMapper.selectById(consentId);
        if (consent == null || !applyId.equals(consent.getApplyId())) {
            throw new ServiceException("授权记录不存在或不属于本次申请");
        }
        if (!consentType.equals(consent.getConsentType())) {
            throw new ServiceException("授权类型与数据类型不匹配");
        }
        if (consent.getRevokedTime() != null) {
            throw new ServiceException("授权已撤回");
        }
        String required = behaviorProperties.requiredMethodFor(consentType);
        if (StringUtils.isBlank(consent.getEvidence())) {
            throw new ServiceException("授权缺少证据");
        }
        if (!ConsentMethodEnum.satisfies(consent.getConsentMethod(), required)) {
            throw new ServiceException("授权方式不满足要求,需" + required);
        }
        return consent;
    }

}
