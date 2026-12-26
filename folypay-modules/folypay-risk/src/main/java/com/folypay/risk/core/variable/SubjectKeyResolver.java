package com.folypay.risk.core.variable;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;

import java.util.Locale;
import java.util.Set;

/**
 * 将上下文主体键解析为主体类型与哈希：显式 TYPE:hash 保留类型，普通客户ID按哈希脱敏。
 */
public final class SubjectKeyResolver {

    private static final Set<String> SUPPORTED_TYPES = Set.of(
        "CUSTOMER", "DEVICE", "PHONE", "IDENTITY", "CONTACT", "ADDRESS", "BANK_ACCOUNT", "STORE");

    private SubjectKeyResolver() {
    }

    public static SubjectKey resolve(String subjectKey) {
        if (StringUtils.isBlank(subjectKey)) {
            throw new ServiceException("主体键不能为空");
        }
        int separator = subjectKey.indexOf(':');
        if (separator > 0) {
            String type = subjectKey.substring(0, separator).toUpperCase(Locale.ROOT);
            String hash = subjectKey.substring(separator + 1);
            if (!SUPPORTED_TYPES.contains(type)) {
                throw new ServiceException("不支持的主体类型: " + type);
            }
            if (StringUtils.isBlank(hash)) {
                throw new ServiceException("主体哈希不能为空");
            }
            return new SubjectKey(type, hash);
        }
        return new SubjectKey("CUSTOMER", EncryptUtils.encryptBySha256(subjectKey));
    }

    public record SubjectKey(String type, String hash) {
    }
}
