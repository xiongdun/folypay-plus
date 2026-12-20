package com.folypay.credit.core.payment;

/** 真实支付渠道 SPI；凭证、签名和供应商状态映射仅存在于适配器内。 */
public interface PaymentChannelGateway {

    /** 配置选择的适配器编码。 */
    String providerCode();

    /** 经批准的渠道是否由该适配器支持。 */
    boolean supports(String channel);

    /** 使用固定的 paymentNo/requestNo 创建交易，返回受理或明确终态。 */
    PaymentChannelResponse create(PaymentChannelRequest request);

    /** 使用原交易身份查询，不创建新交易。 */
    PaymentChannelResponse query(PaymentChannelRequest request);

    /** 获取已受理交易的支付页/参考号/SPEI指令，不重发资金。 */
    default PaymentChannelResponse instruction(PaymentChannelRequest request) {
        return query(request);
    }

    /** 拉取批准业务日/时区/商户/类型范围的渠道对账快照；不支持时不得默认为空文件。 */
    default PaymentSettlementResponse settlement(PaymentSettlementRequest request) {
        throw new UnsupportedOperationException("settlement snapshot is not supported by this provider");
    }
}
