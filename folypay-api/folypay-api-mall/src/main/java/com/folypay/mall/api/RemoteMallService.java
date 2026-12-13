package com.folypay.mall.api;

/**
 * 商城服务远程接口
 *
 * 预留 Dubbo 契约, 后续在此定义跨服务调用的远程方法, 并由 mall 服务的 dubbo 包实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RemoteMallService {

    /**
     * 服务连通性检测
     *
     * @return 服务标识与状态信息
     */
    String ping();

}
