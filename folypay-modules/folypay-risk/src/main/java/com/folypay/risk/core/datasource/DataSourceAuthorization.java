package com.folypay.risk.core.datasource;

import java.time.Instant;
import java.util.Set;

/**
 * 外部数据查询授权快照。
 *
 * @param authorizationId 授权记录ID
 * @param purpose 授权目的
 * @param scopes 授权数据范围
 * @param validFrom 生效时间
 * @param expiresAt 失效时间
 */
public record DataSourceAuthorization(
    Long authorizationId,
    String purpose,
    Set<String> scopes,
    Instant validFrom,
    Instant expiresAt
) {
    public DataSourceAuthorization {
        scopes = scopes == null ? Set.of() : Set.copyOf(scopes);
    }
}
