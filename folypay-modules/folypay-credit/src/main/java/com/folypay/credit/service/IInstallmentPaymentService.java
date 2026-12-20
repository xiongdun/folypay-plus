package com.folypay.credit.service;

import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentVo;

import java.util.List;

/** 客户分期首付/还款入口，负责归属、金额/币种边界和统一支付交易映射。 */
public interface IInstallmentPaymentService {

    RemoteInstallmentPaymentVo start(RemoteInstallmentPaymentBo request);

    RemoteInstallmentPaymentVo get(String mallOrderNo, Long customerId, String paymentNo);

    RemoteInstallmentPaymentVo recover(String mallOrderNo, Long customerId, String paymentNo);

    List<RemoteInstallmentPaymentVo> list(String mallOrderNo, Long customerId, String paymentType);
}
