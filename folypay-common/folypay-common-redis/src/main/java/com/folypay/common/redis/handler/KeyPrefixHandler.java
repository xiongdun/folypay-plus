package com.folypay.common.redis.handler;

import com.folypay.common.core.utils.StringUtils;
import org.redisson.config.NameMapper;

/**
 * redis缓存key前缀处理
 *
 * @author xiongdun
 * @since 2026/12/12
 * @since 2026/12/12
 */
public class KeyPrefixHandler implements NameMapper {

    private final String keyPrefix;

    /**
     * 创建 Redis Key 前缀处理器。
     *
     * @param keyPrefix Key 前缀
     * @author xiongdun
     * @since 2026/12/12
     */
    public KeyPrefixHandler(String keyPrefix) {
        //前缀为空 则返回空前缀
        this.keyPrefix = StringUtils.isBlank(keyPrefix) ? "" : keyPrefix + StringUtils.COLON;
    }

    /**
     * 为原始 Key 增加前缀。
     *
     * @param name 原始 Key
     * @return 带前缀的 Key
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String map(String name) {
        if (StringUtils.isBlank(name)) {
            return null;
        }
        if (StringUtils.isNotBlank(keyPrefix) && !name.startsWith(keyPrefix)) {
            return keyPrefix + name;
        }
        return name;
    }

    /**
     * 去除 Key 前缀。
     *
     * @param name 带前缀的 Key
     * @return 原始 Key
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String unmap(String name) {
        if (StringUtils.isBlank(name)) {
            return null;
        }
        if (StringUtils.isNotBlank(keyPrefix) && name.startsWith(keyPrefix)) {
            return name.substring(keyPrefix.length());
        }
        return name;
    }

}
