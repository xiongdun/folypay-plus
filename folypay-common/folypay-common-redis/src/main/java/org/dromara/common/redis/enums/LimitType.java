package org.dromara.common.redis.enums;

/**
 * 限流类型
 *
 * @author xiongdun
 * @since 2026/12/12
 */

public enum LimitType {
    /**
     * 默认策略全局限流
     */
    DEFAULT,

    /**
     * 根据请求者IP进行限流
     */
    IP,

    /**
     * 实例限流(集群多后端实例)
     */
    CLUSTER
}
