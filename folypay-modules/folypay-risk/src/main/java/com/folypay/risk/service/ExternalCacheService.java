package com.folypay.risk.service;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.datasource.DataSourceResponse;
import com.folypay.risk.domain.RiskExternalCache;
import com.folypay.risk.mapper.RiskExternalCacheMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 外部数据主体结果缓存：响应报文使用数据源凭证派生密钥加密，支持有效期复用与复用次数记录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExternalCacheService {

    private final RiskExternalCacheMapper cacheMapper;
    private final JsonMapper jsonMapper;

    /** 读取有效缓存并解密响应；不存在、过期、状态非成功或解密失败均视为未命中。 */
    public CachedResponse lookup(String cacheKey, String apiKey, Instant now) {
        if (StringUtils.isBlank(cacheKey) || StringUtils.isBlank(apiKey)) {
            return null;
        }
        RiskExternalCache row = cacheMapper.selectByCacheKey(cacheKey);
        if (row == null || !"SUCCESS".equalsIgnoreCase(row.getResponseStatus())) {
            return null;
        }
        Instant at = now == null ? Instant.now() : now;
        if (row.getExpireTime() == null || !row.getExpireTime().toInstant(ZoneOffset.UTC).isAfter(at)) {
            return null;
        }
        if (StringUtils.isBlank(row.getResponseJson())) {
            return null;
        }
        try {
            String json = EncryptUtils.decryptByAes(row.getResponseJson(), encryptionKey(apiKey));
            Map<String, Object> envelope = jsonMapper.readValue(json, Map.class);
            Object value = envelope.get("value");
            if (value == null || envelope.get("eventTime") == null || envelope.get("availableTime") == null) {
                return null;
            }
            Integer httpStatus = envelope.get("httpStatus") instanceof Number number
                ? number.intValue() : null;
            DataSourceResponse response = new DataSourceResponse(value,
                Instant.parse(String.valueOf(envelope.get("eventTime"))),
                Instant.parse(String.valueOf(envelope.get("availableTime"))),
                String.valueOf(envelope.getOrDefault("responseHash", "")),
                String.valueOf(envelope.getOrDefault("responseUri", "")), httpStatus);
            return new CachedResponse(row, response);
        } catch (RuntimeException exception) {
            log.warn("外部数据缓存解密或解析失败，按未命中处理 cacheKeyHash={}",
                Integer.toHexString(String.valueOf(cacheKey).hashCode()));
            return null;
        }
    }

    /** 写入或覆盖有效缓存，响应内容加密后落库。 */
    public void store(String cacheKey, String datasourceCode, String subjectType, String subjectHash,
                      String dataVersion, DataSourceResponse response, BigDecimal costAmount, Duration ttl,
                      String apiKey, Instant now) {
        if (StringUtils.isBlank(cacheKey) || StringUtils.isBlank(apiKey) || response == null
            || ttl == null || ttl.isZero() || ttl.isNegative()) {
            return;
        }
        Instant at = now == null ? Instant.now() : now;
        LocalDateTime fetched = LocalDateTime.ofInstant(at, ZoneOffset.UTC);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("value", response.value());
        envelope.put("eventTime", response.eventTime().toString());
        envelope.put("availableTime", response.availableTime().toString());
        envelope.put("responseHash", StringUtils.blankToDefault(response.responseHash(), ""));
        envelope.put("responseUri", StringUtils.blankToDefault(response.responseUri(), ""));
        envelope.put("httpStatus", response.httpStatus() == null ? 200 : response.httpStatus());
        String encrypted = EncryptUtils.encryptByAes(jsonMapper.writeValueAsString(envelope), encryptionKey(apiKey));
        RiskExternalCache row = cacheMapper.selectByCacheKey(cacheKey);
        if (row == null) {
            row = new RiskExternalCache();
            row.setCacheKey(cacheKey);
            row.setDatasourceCode(datasourceCode);
            row.setSubjectType(subjectType);
            row.setSubjectHash(subjectHash);
            row.setDataVersion(StringUtils.blankToDefault(dataVersion, ""));
            row.setDelFlag("0");
            row.setRemark("reuseCount=0");
            fill(row, response, encrypted, costAmount, fetched, ttl);
            try {
                if (cacheMapper.insert(row) == 1) {
                    return;
                }
            } catch (DuplicateKeyException exception) {
                RiskExternalCache concurrent = cacheMapper.selectByCacheKey(cacheKey);
                if (concurrent != null) {
                    fill(concurrent, response, encrypted, costAmount, fetched, ttl);
                    cacheMapper.updateById(concurrent);
                    return;
                }
                throw exception;
            }
            return;
        }
        fill(row, response, encrypted, costAmount, fetched, ttl);
        cacheMapper.updateById(row);
    }

    /** 记录一次缓存/同决策复用并返回累计复用次数。 */
    public int recordReuse(String cacheKey) {
        if (StringUtils.isBlank(cacheKey)) {
            return 0;
        }
        RiskExternalCache row = cacheMapper.selectByCacheKey(cacheKey);
        if (row == null) {
            return 0;
        }
        int next = reuseCount(row.getRemark()) + 1;
        row.setRemark("reuseCount=" + next);
        cacheMapper.updateById(row);
        return next;
    }

    public int reuseCount(String remark) {
        if (StringUtils.isBlank(remark)) {
            return 0;
        }
        String normalized = remark.trim();
        String digits = normalized.startsWith("reuseCount=")
            ? normalized.substring("reuseCount=".length()) : normalized;
        try {
            return Math.max(0, Integer.parseInt(digits.trim()));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private String encryptionKey(String apiKey) {
        return EncryptUtils.encryptBySha256("risk-external-cache|" + apiKey).substring(0, 32);
    }

    private void fill(RiskExternalCache row, DataSourceResponse response, String encrypted,
                      BigDecimal costAmount, LocalDateTime fetched, Duration ttl) {
        row.setResponseStatus("SUCCESS");
        row.setResponseJson(encrypted);
        row.setResponseHash(StringUtils.blankToDefault(response.responseHash(), ""));
        row.setFetchedTime(fetched);
        row.setExpireTime(fetched.plus(ttl));
        row.setCostAmount(costAmount == null ? BigDecimal.ZERO : costAmount);
    }

    /** 缓存命中的原始响应及对应记录。 */
    public record CachedResponse(RiskExternalCache cacheRecord, DataSourceResponse response) {
    }
}
