package com.folypay.credit.core.payment;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 渠道原始报文只以 AES 密文进入数据库，日志和 API 不返回明文。 */
@Component
@RequiredArgsConstructor
public class PaymentPayloadCipher {

    private final CreditPaymentProperties properties;

    public String encrypt(String raw) {
        return EncryptUtils.encryptByAes(raw, properties.getPayloadKey());
    }

    public String decrypt(String encrypted) {
        return EncryptUtils.decryptByAes(encrypted, properties.getPayloadKey());
    }
}
