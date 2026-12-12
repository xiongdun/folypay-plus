package org.dromara.mall.dubbo;

import org.apache.dubbo.config.annotation.DubboService;
import org.dromara.mall.api.RemoteMallService;
import org.springframework.stereotype.Service;

/**
 * 商城服务远程接口实现
 */
@Service
@DubboService
public class RemoteMallServiceImpl implements RemoteMallService {

    @Override
    public String ping() {
        return "folypay-mall 商城服务 Dubbo 连通正常";
    }

}
