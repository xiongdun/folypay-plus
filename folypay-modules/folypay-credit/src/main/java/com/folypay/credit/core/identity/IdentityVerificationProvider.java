package com.folypay.credit.core.identity;

import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.domain.CreditIdentityVerification;

/** 身份供应商适配边界；真实供应商未选择前没有生产实现。 */
public interface IdentityVerificationProvider {

    /** 供应商标识，如MOCK；结果明确保留来源。 */
    String providerCode();

    /** 当前适配和供应商规则版本。 */
    String providerVersion();

    /** 首次发起，调用方必须先持久化稳定请求号。 */
    IdentityProviderResult start(RemoteIdentityVerificationBo request);

    /** 按原业务请求号查单，禁止在实现内重新发起验证。 */
    IdentityProviderResult query(CreditIdentityVerification verification);
}
