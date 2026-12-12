package org.dromara.credit.dubbo;

import org.apache.dubbo.config.annotation.DubboService;
import org.dromara.credit.api.RemoteCreditService;
import org.springframework.stereotype.Service;

/**
 * 信贷服务远程接口实现
 */
@Service
@DubboService
public class RemoteCreditServiceImpl implements RemoteCreditService {

    @Override
    public String ping() {
        return "folypay-credit 信贷服务 Dubbo 连通正常";
    }

}
