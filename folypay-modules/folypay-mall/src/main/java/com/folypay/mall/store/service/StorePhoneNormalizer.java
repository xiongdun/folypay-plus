package com.folypay.mall.store.service;

import com.folypay.common.core.utils.PhoneNumberUtils;

/** 门店代客订单手机号规范化与匹配键计算。 */
public final class StorePhoneNormalizer {

    public record PhoneIdentity(String normalized, String region, String hash) {
    }

    private StorePhoneNormalizer() {
    }

    public static PhoneIdentity normalize(String raw) {
        PhoneNumberUtils.PhoneIdentity identity = PhoneNumberUtils.normalize(raw);
        return new PhoneIdentity(identity.normalized(), identity.region(), identity.hash());
    }

    public static boolean matches(String hash, String rawPhone) {
        return PhoneNumberUtils.matches(hash, rawPhone);
    }
}
