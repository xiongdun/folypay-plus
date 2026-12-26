package com.folypay.credit.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 行为数据配置: 采集开关、数据类型与授权类型的对应关系、各授权类型的最低同意方式、文件加密与哈希密钥
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@Component
@ConfigurationProperties(prefix = "credit.behavior")
public class CreditBehaviorProperties {

    /**
     * 默认的最低同意方式(未单独配置的授权类型按此要求)
     */
    public static final String DEFAULT_REQUIRED_METHOD = "EXPRESS";

    /**
     * 采集开关: 数据类型 -> 是否开启, 默认全部关闭
     */
    private Map<String, Boolean> collectSwitches = new HashMap<>();

    /**
     * 数据类型 -> 授权类型
     */
    private Map<String, String> consentTypes = new HashMap<>();

    /**
     * 授权类型 -> 最低同意方式(TACIT/EXPRESS/EXPRESS_WRITTEN)
     */
    private Map<String, String> consentMethods = new HashMap<>();

    /**
     * 行为数据文件加密密钥(AES, 16/24/32位), 未配置时拒绝上传
     */
    private String fileEncryptKey;

    /**
     * 结构化行为事件采集总开关, 默认关闭
     */
    private boolean eventEnabled;

    /**
     * 允许接收的行为事件类型, 启用事件采集时必须显式配置
     */
    private List<String> eventAllowedTypes = new ArrayList<>();

    /**
     * 单批事件最大数量
     */
    private int eventBatchSize = 200;

    /**
     * 行为事件保留天数
     */
    private int eventRetentionDays = 180;

    /**
     * 行为数据加密文件保留天数
     */
    private int fileRetentionDays = 180;

    /**
     * 哈希索引密钥(HMAC-SHA256), 未配置时拒绝上传
     */
    private String hashKey;

    /**
     * 当前哈希索引密钥版本
     */
    private String hashKeyVersion;

    /**
     * 某数据类型是否开启采集
     *
     * @param behaviorType 数据类型编码
     * @return 开启返回true, 未配置返回false
     */
    public boolean isCollectEnabled(String behaviorType) {
        return Boolean.TRUE.equals(collectSwitches.get(behaviorType));
    }

    /**
     * 某数据类型对应的授权类型
     *
     * @param behaviorType 数据类型编码
     * @return 授权类型编码, 未配置返回null
     */
    public String consentTypeFor(String behaviorType) {
        return consentTypes.get(behaviorType);
    }

    /**
     * 某授权类型的最低同意方式
     *
     * @param consentType 授权类型编码
     * @return 最低同意方式, 未配置返回明示同意
     */
    public String requiredMethodFor(String consentType) {
        return consentMethods.getOrDefault(consentType, DEFAULT_REQUIRED_METHOD);
    }

    /**
     * 某行为事件类型是否允许接收
     *
     * @param eventType 事件类型编码
     * @return 总开关开启且类型在允许清单内返回true
     */
    public boolean isEventAllowed(String eventType) {
        return eventEnabled && eventType != null && eventAllowedTypes != null
            && eventAllowedTypes.contains(eventType);
    }

}
