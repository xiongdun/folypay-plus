package com.folypay.risk.core.datasource;

import com.folypay.common.core.utils.StringUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 从决策请求冻结上下文中解析外部数据授权快照，缺失或格式非法一律视为无授权。
 */
final class ExternalAuthorizationResolver {

    private ExternalAuthorizationResolver() {
    }

    static DataSourceAuthorization resolve(Map<String, ?> contextValues, String dataSourceCode, Set<String> aliases) {
        if (contextValues == null || contextValues.isEmpty()) {
            return null;
        }
        Set<String> candidateKeys = new LinkedHashSet<>();
        candidateKeys.add("externalAuthorization:" + dataSourceCode);
        for (String alias : aliases) {
            candidateKeys.add("externalAuthorization:" + alias);
        }
        candidateKeys.add("externalAuthorization");
        for (String candidate : candidateKeys) {
            for (Map.Entry<String, ?> entry : contextValues.entrySet()) {
                if (!candidate.equalsIgnoreCase(entry.getKey())) {
                    continue;
                }
                Object raw = firstNonNull(entry.getValue(), contextValues.get(entry.getKey()));
                DataSourceAuthorization authorization = parse(raw);
                if (authorization != null) {
                    return authorization;
                }
            }
        }
        return null;
    }

    private static Object firstNonNull(Object first, Object second) {
        return second != null ? second : first;
    }

    private static DataSourceAuthorization parse(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof DataSourceAuthorization authorization) {
            return authorization;
        }
        if (!(raw instanceof Map<?, ?> map)) {
            return null;
        }
        String purpose = text(map.get("purpose"));
        if (StringUtils.isBlank(purpose)) {
            return null;
        }
        Long authorizationId = longValue(map.get("authorizationId"));
        Set<String> scopes = scopes(map.get("scopes"));
        if (scopes.isEmpty()) {
            return null;
        }
        Instant validFrom = instant(map.get("validFrom"));
        Instant expiresAt = instant(map.get("expiresAt"));
        return new DataSourceAuthorization(authorizationId, purpose, scopes, validFrom, expiresAt);
    }

    private static Set<String> scopes(Object raw) {
        Set<String> result = new LinkedHashSet<>();
        if (raw instanceof Collection<?> collection) {
            for (Object value : collection) {
                if (value != null && StringUtils.isNotBlank(String.valueOf(value))) {
                    result.add(String.valueOf(value).trim());
                }
            }
        } else if (raw instanceof String text) {
            for (String token : text.split(",")) {
                if (StringUtils.isNotBlank(token)) {
                    result.add(token.trim());
                }
            }
        }
        return result;
    }

    private static String text(Object raw) {
        return raw == null ? null : String.valueOf(raw);
    }

    private static Long longValue(Object raw) {
        if (raw instanceof Number number) {
            return number.longValue();
        }
        if (raw instanceof String text && StringUtils.isNotBlank(text)) {
            try {
                return Long.valueOf(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static Instant instant(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Instant instant) {
            return instant;
        }
        if (raw instanceof Number number) {
            long value = number.longValue();
            return value > 100_000_000_000L ? Instant.ofEpochMilli(value) : Instant.ofEpochSecond(value);
        }
        if (raw instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            try {
                return Instant.parse(trimmed);
            } catch (RuntimeException ignored) {
                try {
                    return LocalDateTime.parse(trimmed).toInstant(ZoneOffset.UTC);
                } catch (RuntimeException malformed) {
                    return null;
                }
            }
        }
        return null;
    }
}
