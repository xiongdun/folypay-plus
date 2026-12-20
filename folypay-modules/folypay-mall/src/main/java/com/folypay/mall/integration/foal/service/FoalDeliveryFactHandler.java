package com.folypay.mall.integration.foal.service;

/** 将已验证的外部交付事实交给 mall 既有交付主链，禁止在 FOAL 包复制信贷逻辑。 */
public interface FoalDeliveryFactHandler {

    void confirmExternalDelivery(String internalOrderNo, String deliveryRequestId,
                                 String evidenceEventId, String verifiedVin);
}
