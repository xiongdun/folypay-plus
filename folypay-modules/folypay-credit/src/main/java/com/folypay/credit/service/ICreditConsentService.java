package com.folypay.credit.service;

import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.domain.CreditCustomerConsent;

import java.util.List;

/**
 * 进件授权记录 服务层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface ICreditConsentService {

    /**
     * 保存一次申请下的授权记录
     *
     * @param consents   授权信息列表
     * @param applyId    授信申请ID
     * @param customerId 借款人客户ID(冗余)
     * @param basic      借款人基本信息(用于冗余身份字段)
     * @return 已保存的授权记录
     */
    List<CreditCustomerConsent> saveConsents(List<ConsentInfo> consents, Long applyId, Long customerId, CustomerBasicInfo basic);

    /**
     * 撤回授权
     *
     * @param consentId 授权记录ID
     */
    void revokeConsent(Long consentId);

    /** 正式资料变更前逻辑删除旧授权分区，原记录仍保留审计删除标记。 */
    void deleteByApplyId(Long applyId);

    /** 撤回指定申请、指定授权类型下尚未撤回的记录。 */
    void revokeActiveConsents(Long applyId, String consentType);

    /**
     * 校验并返回有效的授权记录: 须属于指定申请、类型一致、未撤回, 且同意方式满足该授权类型的最低要求
     *
     * @param consentId    授权记录ID
     * @param applyId      授信申请ID
     * @param consentType  要求的授权类型
     * @return 有效的授权记录
     */
    CreditCustomerConsent requireValidConsent(Long consentId, Long applyId, String consentType);

    /**
     * 从申请已落库授权中解析指定类型的最新有效授权: 未撤回且证据、同意方式满足最低要求。
     *
     * @param applyId     授信申请ID
     * @param consentType 授权类型
     * @return 有效的授权记录
     */
    CreditCustomerConsent requireActiveValidConsent(Long applyId, String consentType);

}
