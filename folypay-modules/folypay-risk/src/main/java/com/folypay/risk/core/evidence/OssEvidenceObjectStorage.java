package com.folypay.risk.core.evidence;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.oss.client.OssClient;
import com.folypay.common.oss.factory.OssFactory;
import com.folypay.risk.config.properties.RiskEvidenceProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.UncheckedIOException;

/**
 * 将风险证据对象操作适配到现有 common-oss 客户端。
 */
@Component
@RequiredArgsConstructor
public class OssEvidenceObjectStorage implements EvidenceObjectStorage {

    private static final String URI_PREFIX = "oss://";

    private final RiskEvidenceProperties properties;

    @Override
    public String put(String objectKey, byte[] content) {
        String configKey = requireConfigKey();
        OssClient client = OssFactory.instance(configKey);
        client.upload(objectKey, content);
        return URI_PREFIX + configKey + "/" + objectKey;
    }

    @Override
    public byte[] get(String uri) {
        if (uri == null || !uri.startsWith(URI_PREFIX)) {
            throw new ServiceException("证据对象 URI 非法");
        }
        String location = uri.substring(URI_PREFIX.length());
        int separator = location.indexOf('/');
        if (separator <= 0 || separator == location.length() - 1) {
            throw new ServiceException("证据对象 URI 缺少配置键或对象键");
        }
        String configKey = location.substring(0, separator);
        String objectKey = location.substring(separator + 1);
        try {
            return OssFactory.instance(configKey).download(objectKey, (result, input) -> {
                try {
                    return input.readAllBytes();
                } catch (java.io.IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            });
        } catch (UncheckedIOException exception) {
            throw new ServiceException("读取证据对象失败: " + exception.getCause().getMessage());
        }
    }

    private String requireConfigKey() {
        if (StringUtils.isBlank(properties.getOssConfigKey())) {
            throw new ServiceException("风险证据 OSS 配置键不能为空");
        }
        return properties.getOssConfigKey().trim();
    }
}
