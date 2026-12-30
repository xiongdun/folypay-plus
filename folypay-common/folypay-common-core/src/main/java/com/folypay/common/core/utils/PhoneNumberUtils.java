package com.folypay.common.core.utils;

import com.folypay.common.core.constant.RegexConstants;
import com.folypay.common.core.exception.ServiceException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 通用手机号规范化工具：统一处理国家码、分隔符和匹配哈希。
 */
public final class PhoneNumberUtils {

    private static final Pattern ALLOWED_FORMAT = Pattern.compile(RegexConstants.PHONE_NUMBER);

    public record PhoneIdentity(String normalized, String region, String hash) {
    }

    private PhoneNumberUtils() {
    }

    public static PhoneIdentity normalize(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("手机号不能为空");
        }
        String trimmed = raw.trim();
        if (!ALLOWED_FORMAT.matcher(trimmed).matches()) {
            throw new ServiceException("手机号格式无效");
        }
        String digits = trimmed.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            throw new ServiceException("手机号格式无效");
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
            throw new ServiceException("手机号格式无效");
        }
        if (normalized.length() < 11 || normalized.length() > 15) {
            throw new ServiceException("手机号格式无效");
        }
        return new PhoneIdentity(normalized, region, sha256Hex(normalized));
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

    public static boolean isValid(String rawPhone) {
        try {
            normalize(rawPhone);
            return true;
        } catch (ServiceException exception) {
            return false;
        }
    }

    /**
     * 查询兼容候选值：新增数据统一保存规范化号码，同时兼容历史带加号或省略国家码的存量格式。
     */
    public static Set<String> lookupCandidates(String rawPhone) {
        PhoneIdentity identity = normalize(rawPhone);
        LinkedHashSet<String> candidates = new LinkedHashSet<>();
        String normalized = identity.normalized();
        candidates.add(rawPhone.trim());
        candidates.add(normalized);
        candidates.add("+" + normalized);
        if ("52".equals(identity.region()) && normalized.length() == 12) {
            candidates.add(normalized.substring(2));
        } else if ("86".equals(identity.region()) && normalized.length() == 13) {
            candidates.add(normalized.substring(2));
        } else if ("1".equals(identity.region()) && normalized.length() == 11) {
            candidates.add(normalized.substring(1));
        }
        return candidates;
    }

    private static String regionOfInternational(String digits) {
        if (digits.startsWith("52")) return "52";
        if (digits.startsWith("86")) return "86";
        if (digits.startsWith("1")) return "1";
        return digits.length() >= 2 ? digits.substring(0, 2) : "52";
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 不可用", exception);
        }
    }
}
