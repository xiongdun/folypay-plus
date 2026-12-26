package com.folypay.credit.service.impl;

import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.oss.client.OssClient;
import com.folypay.common.oss.factory.OssFactory;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.domain.CreditCustomerBehavior;
import com.folypay.credit.domain.CreditCustomerBehaviorItem;
import com.folypay.credit.enums.BehaviorTypeEnum;
import com.folypay.credit.mapper.CreditCustomerBehaviorItemMapper;
import com.folypay.credit.mapper.CreditCustomerBehaviorMapper;
import com.folypay.credit.service.ICreditBehaviorParseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 行为文件安全解析实现：内存解密、按类型提取最小统计量、HMAC 哈希特征、
 * 只落聚合摘要与哈希值，不记录明文。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@RequiredArgsConstructor
@Service
public class CreditBehaviorParseServiceImpl implements ICreditBehaviorParseService {

    private static final String PARSED_PREFIX = "PARSED:";

    private static final String EXPIRED_PREFIX = "EXPIRED:";

    private final CreditCustomerBehaviorMapper behaviorMapper;
    private final CreditCustomerBehaviorItemMapper behaviorItemMapper;
    private final CreditBehaviorProperties behaviorProperties;
    private final JsonMapper jsonMapper;

    @Override
    public String parse(Long behaviorId) {
        if (behaviorId == null) {
            throw new ServiceException("行为数据记录ID不能为空");
        }
        CreditCustomerBehavior behavior = behaviorMapper.selectById(behaviorId);
        if (behavior == null) {
            throw new ServiceException("行为数据记录不存在");
        }
        String remark = StringUtils.blankToDefault(behavior.getRemark(), "");
        if (remark.startsWith(PARSED_PREFIX)) {
            return remark.substring(PARSED_PREFIX.length());
        }
        if (remark.startsWith(EXPIRED_PREFIX)) {
            return null;
        }
        BehaviorTypeEnum type = BehaviorTypeEnum.of(behavior.getBehaviorType());
        if (type == null) {
            throw new ServiceException("行为数据类型不合法");
        }
        String fileEncryptKey = behaviorProperties.getFileEncryptKey();
        String hashKey = behaviorProperties.getHashKey();
        if (StringUtils.isBlank(fileEncryptKey) || StringUtils.isBlank(hashKey)) {
            throw new ServiceException("行为数据解析密钥配置缺失");
        }
        byte[] encrypted = readEncryptedFile(behavior.getFileKey());
        byte[] plain = decryptFile(encrypted, fileEncryptKey);
        JsonNode root;
        try {
            root = jsonMapper.readTree(plain);
        } catch (RuntimeException exception) {
            throw new ServiceException("行为数据文件格式错误");
        }
        if (root == null || !root.isArray()) {
            throw new ServiceException("行为数据文件格式错误");
        }
        List<String> values = extractValues(root, type);
        List<String> hashes = hashValues(values, hashKey);
        String summaryJson = buildSummary(type, root.size(), values, hashes);
        ensureHashItems(behavior, type, hashes);
        behavior.setRemark(PARSED_PREFIX + summaryJson);
        behavior.setUpdateTime(LocalDateTime.now());
        if (behaviorMapper.updateById(behavior) <= 0) {
            throw new ServiceException("行为摘要保存失败");
        }
        return summaryJson;
    }

    @Override
    public int parsePending(int limit) {
        int batch = limit <= 0 ? 50 : Math.min(limit, 500);
        List<CreditCustomerBehavior> rows = behaviorMapper.selectPendingParse(batch);
        int parsed = 0;
        if (rows == null) {
            return 0;
        }
        for (CreditCustomerBehavior row : rows) {
            try {
                if (parse(row.getId()) != null) {
                    parsed++;
                }
            } catch (RuntimeException ignored) {
                // 单条解析失败不输出文件内容，不阻断其他记录
            }
        }
        return parsed;
    }

    @Override
    public int cleanupExpired(LocalDateTime now) {
        int retentionDays = behaviorProperties.getFileRetentionDays() > 0
            ? behaviorProperties.getFileRetentionDays() : behaviorProperties.getEventRetentionDays();
        if (retentionDays <= 0) {
            return 0;
        }
        LocalDateTime reference = now == null ? LocalDateTime.now() : now;
        LocalDateTime cutoff = reference.minusDays(retentionDays);
        List<CreditCustomerBehavior> rows = behaviorMapper.selectExpiredForCleanup(cutoff, 500);
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        int cleaned = 0;
        for (CreditCustomerBehavior row : rows) {
            try {
                if (StringUtils.isNotBlank(row.getFileKey())) {
                    deleteEncryptedFile(row.getFileKey());
                }
                row.setRemark(EXPIRED_PREFIX + reference);
                row.setUpdateTime(reference);
                behaviorMapper.updateById(row);
                cleaned++;
            } catch (RuntimeException ignored) {
                // 清理失败保留原记录，下次任务重试
            }
        }
        return cleaned;
    }

    /**
     * 读取加密文件内容，独立方法便于测试替换。
     */
    byte[] readEncryptedFile(String key) {
        if (StringUtils.isBlank(key)) {
            throw new ServiceException("行为文件存储键缺失");
        }
        OssClient client = OssFactory.instance();
        return client.download(key, (result, inputStream) -> {
            try {
                return inputStream.readAllBytes();
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        });
    }

    /**
     * 删除已到期加密文件，独立方法便于测试替换。
     */
    void deleteEncryptedFile(String key) {
        OssFactory.instance().delete(key);
    }

    private byte[] decryptFile(byte[] encrypted, String fileEncryptKey) {
        try {
            return CreditBehaviorServiceImpl.decrypt(encrypted, fileEncryptKey);
        } catch (RuntimeException exception) {
            // 不向调用方与日志暴露密钥或底层异常细节
            throw new ServiceException("行为数据解密失败");
        }
    }

    private List<String> extractValues(JsonNode root, BehaviorTypeEnum type) {
        List<String> values = new ArrayList<>();
        for (JsonNode node : root) {
            String value = plainValueOf(node, type);
            if (StringUtils.isNotBlank(value)) {
                values.add(value.trim());
            }
        }
        return values;
    }

    private String plainValueOf(JsonNode node, BehaviorTypeEnum type) {
        if (node == null || !node.isObject()) {
            return null;
        }
        return switch (type) {
            case CONTACT_BOOK, CALL_LOG -> text(node, "phone");
            case INSTALLED_APPS -> text(node, "package");
            case LOCATION_HISTORY -> locationGrid(node);
        };
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private String locationGrid(JsonNode node) {
        JsonNode lat = node.get("lat");
        JsonNode lng = node.get("lng");
        if (lat == null || lng == null || !lat.isNumber() || !lng.isNumber()) {
            return null;
        }
        return lat.decimalValue().setScale(3, RoundingMode.HALF_UP).toPlainString() + ","
            + lng.decimalValue().setScale(3, RoundingMode.HALF_UP).toPlainString();
    }

    private List<String> hashValues(List<String> values, String hashKey) {
        HMac mac = new HMac(HmacAlgorithm.HmacSHA256, hashKey.getBytes(StandardCharsets.UTF_8));
        List<String> hashes = new ArrayList<>(values.size());
        for (String value : values) {
            hashes.add(mac.digestHex(value));
        }
        return hashes;
    }

    private String buildSummary(BehaviorTypeEnum type, int recordCount, List<String> values, List<String> hashes) {
        Map<String, Integer> frequency = new HashMap<>();
        for (String hash : hashes) {
            frequency.merge(hash, 1, Integer::sum);
        }
        int distinct = frequency.size();
        int duplicate = values.size() - distinct;
        BigDecimal duplicateRatio = ratio(duplicate, values.size());
        int maxFrequency = frequency.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        BigDecimal topShare = ratio(maxFrequency, values.size());
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("type", type.getCode());
        summary.put("recordCount", recordCount);
        summary.put("validCount", values.size());
        summary.put("invalidCount", Math.max(0, recordCount - values.size()));
        summary.put("distinctHashCount", distinct);
        summary.put("duplicateCount", duplicate);
        summary.put("duplicateRatio", duplicateRatio);
        summary.put("maxHashFrequency", maxFrequency);
        summary.put("topHashShare", topShare);
        summary.put("hashKeyVersion", StringUtils.blankToDefault(behaviorProperties.getHashKeyVersion(), ""));
        if (type == BehaviorTypeEnum.CALL_LOG) {
            summary.put("nightCallRatio", "0.0000");
        } else if (type == BehaviorTypeEnum.LOCATION_HISTORY) {
            summary.put("distinctLocationGrids", distinct);
        } else if (type == BehaviorTypeEnum.CONTACT_BOOK) {
            summary.put("distinctContactCount", distinct);
        } else if (type == BehaviorTypeEnum.INSTALLED_APPS) {
            summary.put("distinctPackageCount", distinct);
        }
        return jsonMapper.writeValueAsString(summary);
    }

    private BigDecimal ratio(int part, int total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(part).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
    }

    private void ensureHashItems(CreditCustomerBehavior behavior, BehaviorTypeEnum type, List<String> hashes) {
        if (hashes.isEmpty() || behaviorItemMapper.countByBehaviorId(behavior.getId()) > 0) {
            return;
        }
        Set<String> unique = new LinkedHashSet<>(hashes);
        List<CreditCustomerBehaviorItem> items = new ArrayList<>(unique.size());
        for (String hash : unique) {
            CreditCustomerBehaviorItem item = new CreditCustomerBehaviorItem();
            item.setBehaviorId(behavior.getId());
            item.setApplyId(behavior.getApplyId());
            item.setCustomerId(behavior.getCustomerId());
            item.setHashType(type.getHashType());
            item.setHashValue(hash);
            item.setKeyVersion(StringUtils.blankToDefault(behaviorProperties.getHashKeyVersion(), ""));
            items.add(item);
        }
        behaviorItemMapper.insertBatch(items);
    }
}
