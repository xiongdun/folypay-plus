package com.folypay.mall.store.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;

/** 门店代客订单手机号规范化与匹配键计算。 */
public final class StorePhoneNormalizer {

    public record PhoneIdentity(String normalized, String region, String hash) {
    }

    private StorePhoneNormalizer() {
    }

    public static PhoneIdentity normalize(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("客户手机号不能为空");
        }
        String trimmed = raw.trim();
        String digits = trimmed.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            throw new ServiceException("客户手机号格式无效");
        }
        String normalized;
        String region;
        if (trimmed.startsWith("+")) {
            normalized = digits;
            region = regionOfInternational(digits);
        } else if (digits.length() == 10) {
            region = "52";
            normalized = region + digits;
        } else if (digits.length() == 11 && digits.startsWith("1")) {
            region = "1";
            normalized = digits;
        } else if (digits.length() == 12 && digits.startsWith("52")) {
            region = "52";
            normalized = digits;
        } else if (digits.length() == 13 && digits.startsWith("86")) {
            region = "86";
            normalized = digits;
        } else if (digits.length() >= 11 && digits.length() <= 15) {
            region = digits.substring(0, 2);
            normalized = digits;
        } else {
            throw new ServiceException("客户手机号格式无效");
        }
        if (normalized.length() < 11 || normalized.length() > 15) {
            throw new ServiceException("客户手机号格式无效");
        }
        return new PhoneIdentity(normalized, region, DigestUtil.sha256Hex(normalized));
    }

    public static boolean matches(String hash, String rawPhone) {
        if (StringUtils.isBlank(hash) || StringUtils.isBlank(rawPhone)) {
            return false;
        }
        try {
            return hash.equals(normalize(rawPhone).hash());
        } catch (ServiceException exception) {
            return false;
        }
    }

    private static String regionOfInternational(String digits) {
        if (digits.startsWith("52")) return "52";
        if (digits.startsWith("86")) return "86";
        if (digits.startsWith("1")) return "1";
        return digits.length() >= 2 ? digits.substring(0, 2) : "52";
    }
}
