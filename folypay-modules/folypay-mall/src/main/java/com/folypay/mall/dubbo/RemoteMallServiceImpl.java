package com.folypay.mall.dubbo;

import org.apache.dubbo.config.annotation.DubboService;
import com.folypay.mall.api.RemoteMallService;
import org.springframework.stereotype.Service;

/**
 * 商城服务远程接口实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Service
@DubboService
public class RemoteMallServiceImpl implements RemoteMallService {

    /**
     * ping
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String ping() {
        return "folypay-mall 商城服务 Dubbo 连通正常";
    }

}
