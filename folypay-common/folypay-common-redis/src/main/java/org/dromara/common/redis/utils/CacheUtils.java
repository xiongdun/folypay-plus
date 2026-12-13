package org.dromara.common.redis.utils;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dromara.common.core.utils.SpringUtils;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

/**
 * 缓存操作工具类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
@SuppressWarnings(value = {"unchecked"})
public class CacheUtils {

    /**
     * 获取缓存值
     *
     * @param cacheNames 缓存组名称
     * @param key        缓存key
     * @author xiongdun
     * @since 2026/12/12
     */
    public static <T> T get(String cacheNames, Object key) {
        Cache.ValueWrapper wrapper = getRequiredCache(cacheNames).get(key);
        return wrapper != null ? (T) wrapper.get() : null;
    }

    /**
     * 保存缓存值
     *
     * @param cacheNames 缓存组名称
     * @param key        缓存key
     * @param value      缓存值
     * @author xiongdun
     * @since 2026/12/12
     */
    public static void put(String cacheNames, Object key, Object value) {
        getRequiredCache(cacheNames).put(key, value);
    }

    /**
     * 删除缓存值
     *
     * @param cacheNames 缓存组名称
     * @param key        缓存key
     * @author xiongdun
     * @since 2026/12/12
     */
    public static void evict(String cacheNames, Object key) {
        getRequiredCache(cacheNames).evict(key);
    }

    /**
     * 清空缓存值
     *
     * @param cacheNames 缓存组名称
     * @author xiongdun
     * @since 2026/12/12
     */
    public static void clear(String cacheNames) {
        getRequiredCache(cacheNames).clear();
    }

    private static Cache getRequiredCache(String cacheNames) {
        Cache cache = CacheManagerHolder.CACHE_MANAGER.getCache(cacheNames);
        if (cache == null) {
            throw new IllegalArgumentException("Cache '" + cacheNames + "' does not exist.");
        }
        return cache;
    }

    /**
     * CacheManagerHolder 类
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    private static class CacheManagerHolder {
        private static final CacheManager CACHE_MANAGER = SpringUtils.getBean(CacheManager.class);
    }

}
