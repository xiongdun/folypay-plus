package com.folypay.credit.service.impl;

import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.oss.client.OssClient;
import com.folypay.common.oss.factory.OssFactory;
import com.folypay.common.oss.model.Options;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUpload;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUploadResult;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomerBehavior;
import com.folypay.credit.domain.CreditCustomerBehaviorItem;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.enums.BehaviorTypeEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditCustomerBehaviorItemMapper;
import com.folypay.credit.mapper.CreditCustomerBehaviorMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.service.ICreditBehaviorService;
import com.folypay.credit.service.ICreditConsentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * 行为数据上传 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@Service
public class CreditBehaviorServiceImpl implements ICreditBehaviorService {

    private static final String FILE_CONTENT_TYPE = "application/octet-stream";

    private final CreditApplyMapper applyMapper;
    private final CustomerInfoMapper customerInfoMapper;
    private final CreditCustomerBehaviorMapper behaviorMapper;
    private final CreditCustomerBehaviorItemMapper behaviorItemMapper;
    private final ICreditConsentService consentService;
    private final CreditBehaviorProperties behaviorProperties;
    private final JsonMapper jsonMapper;

    /**
     * upload behavior data
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteBehaviorUploadResult upload(RemoteBehaviorUpload request) {
        // 1. 申请存在
        CreditApply apply = applyMapper.lambda()
            .eq(CreditApply::getApplyNo, request.getApplyNo())
            .one();
        if (apply == null) {
            throw new ServiceException("授信申请不存在:" + request.getApplyNo());
        }
        // 2. 采集开关已开启
        BehaviorTypeEnum type = BehaviorTypeEnum.of(request.getBehaviorType());
        if (type == null) {
            throw new ServiceException("行为数据类型不合法:" + request.getBehaviorType());
        }
        if (!behaviorProperties.isCollectEnabled(type.getCode())) {
            throw new ServiceException("该数据类型未开放采集:" + type.getLabel());
        }
        // 3. 授权有效且未撤回, 同意方式满足要求
        String consentType = behaviorProperties.consentTypeFor(type.getCode());
        if (StringUtils.isBlank(consentType)) {
            throw new ServiceException("该数据类型未配置授权类型:" + type.getLabel());
        }
        consentService.requireValidConsent(request.getConsentId(), apply.getApplyId(), consentType);

        // 4. 解析条数与待哈希的明文
        List<String> plainValues = extractPlainValues(request.getData(), type);
        String fileKey = behaviorProperties.getFileEncryptKey();
        if (StringUtils.isBlank(fileKey)) {
            throw new ServiceException("未配置行为数据文件加密密钥");
        }
        String hashKey = behaviorProperties.getHashKey();
        if (StringUtils.isBlank(hashKey)) {
            throw new ServiceException("未配置行为数据哈希密钥");
        }
        // 5. 整份数据加密后写入对象存储
        byte[] encrypted = encrypt(request.getData(), fileKey);
        String key = "credit/behavior/" + apply.getApplyId() + "/" + type.getCode() + "/" + IdWorker.getId() + ".enc";
        String fileUrl = storeEncryptedFile(key, encrypted);

        try {
            // 6. 保存摘要与哈希索引
            CreditCustomerBehavior behavior = saveBehavior(request, apply, type, plainValues.size(), fileUrl, key, encrypted);
            saveBehaviorItems(behavior, apply.getCustomerId(), type, plainValues, hashKey);
            RemoteBehaviorUploadResult result = new RemoteBehaviorUploadResult();
            result.setBehaviorId(behavior.getId());
            result.setApplyId(apply.getApplyId());
            result.setBehaviorType(type.getCode());
            result.setRecordCount(behavior.getRecordCount());
            result.setHashCount(plainValues.size());
            result.setFileUrl(fileUrl);
            result.setFileHash(behavior.getFileHash());
            return result;
        } catch (RuntimeException e) {
            try {
                deleteEncryptedFile(key);
            } catch (RuntimeException ignored) {
                // 文件清理失败不掩盖原始异常
            }
            throw e;
        }
    }

    /**
     * 将加密后的文件写入对象存储(独立方法便于测试)
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    String storeEncryptedFile(String key, byte[] encrypted) {
        OssClient client = OssFactory.instance();
        return client.upload(key, encrypted, Options.builder().setContentType(FILE_CONTENT_TYPE)).url();
    }

    /**
     * 删除已写入的对象存储文件(独立方法便于测试)
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    void deleteEncryptedFile(String key) {
        OssFactory.instance().delete(key);
    }

    private CreditCustomerBehavior saveBehavior(RemoteBehaviorUpload request, CreditApply apply, BehaviorTypeEnum type,
                                                int recordCount, String fileUrl, String fileKey, byte[] encrypted) {
        CustomerInfo customerInfo = customerInfoMapper.selectById(apply.getCustomerId());
        CreditCustomerBehavior behavior = new CreditCustomerBehavior();
        behavior.setApplyId(apply.getApplyId());
        behavior.setCustomerId(apply.getCustomerId());
        if (customerInfo != null) {
            behavior.setDocumentType(customerInfo.getDocumentType());
            behavior.setDocumentNumber(customerInfo.getDocumentNumber());
            behavior.setCustomerName(customerInfo.getCustomerName());
        }
        behavior.setBehaviorType(type.getCode());
        behavior.setRecordCount(recordCount);
        behavior.setFileUrl(fileUrl);
        behavior.setFileKey(fileKey);
        behavior.setFileHash(DigestUtil.sha256Hex(encrypted));
        behavior.setFileSize((long) encrypted.length);
        behavior.setConsentId(request.getConsentId());
        behavior.setSource(request.getSource());
        behaviorMapper.insert(behavior);
        return behavior;
    }

    private void saveBehaviorItems(CreditCustomerBehavior behavior, Long customerId, BehaviorTypeEnum type,
                                   List<String> plainValues, String hashKey) {
        HMac mac = new HMac(HmacAlgorithm.HmacSHA256, hashKey.getBytes(StandardCharsets.UTF_8));
        List<CreditCustomerBehaviorItem> items = new ArrayList<>(plainValues.size());
        for (String plain : plainValues) {
            CreditCustomerBehaviorItem item = new CreditCustomerBehaviorItem();
            item.setBehaviorId(behavior.getId());
            item.setApplyId(behavior.getApplyId());
            item.setCustomerId(customerId);
            item.setHashType(type.getHashType());
            item.setHashValue(mac.digestHex(plain));
            item.setKeyVersion(behaviorProperties.getHashKeyVersion());
            items.add(item);
        }
        if (!items.isEmpty()) {
            behaviorItemMapper.insertBatch(items);
        }
    }

    /**
     * 解析JSON数组, 按数据类型取出需要建立哈希索引的字段明文
     */
    private List<String> extractPlainValues(byte[] data, BehaviorTypeEnum type) {
        if (data == null || data.length == 0) {
            throw new ServiceException("行为数据文件不能为空");
        }
        JsonNode root;
        try {
            root = jsonMapper.readTree(data);
        } catch (RuntimeException e) {
            throw new ServiceException("行为数据文件格式错误,须为JSON数组");
        }
        if (root == null || !root.isArray()) {
            throw new ServiceException("行为数据文件格式错误,须为JSON数组");
        }
        List<String> values = new ArrayList<>();
        for (JsonNode node : root) {
            String plain = plainValueOf(node, type);
            if (StringUtils.isNotBlank(plain)) {
                values.add(plain);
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
            // 位置按约百米网格取整后再哈希, 不保留精确坐标
            case LOCATION_HISTORY -> grid(node);
        };
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private String grid(JsonNode node) {
        JsonNode lat = node.get("lat");
        JsonNode lng = node.get("lng");
        if (lat == null || lng == null || !lat.isNumber() || !lng.isNumber()) {
            return null;
        }
        return lat.decimalValue().setScale(3, RoundingMode.HALF_UP).toPlainString() + ","
            + lng.decimalValue().setScale(3, RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * 整份数据加密: 先Base64编码再AES加密, 可按相反顺序解密还原
     */
    private byte[] encrypt(byte[] data, String fileKey) {
        try {
            String base64 = Base64.getEncoder().encodeToString(data);
            return EncryptUtils.encryptByAesHex(base64, fileKey).getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException exception) {
            // 不向调用方透传密钥、密钥片段或底层加密参数错误
            throw new ServiceException("行为数据加密配置或处理失败");
        }
    }

    /**
     * 解密行为数据文件(与encrypt相反)
     */
    static byte[] decrypt(byte[] encrypted, String fileKey) {
        String base64 = EncryptUtils.decryptByAes(new String(encrypted, StandardCharsets.UTF_8), fileKey);
        return Base64.getDecoder().decode(base64);
    }

}
