package org.dromara.risk.dubbo;

import org.apache.dubbo.config.annotation.DubboService;
import org.dromara.risk.api.RemoteRiskService;
import org.springframework.stereotype.Service;

/**
 * 风控服务远程接口实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Service
@DubboService
public class RemoteRiskServiceImpl implements RemoteRiskService {

    /**
     * ping
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String ping() {
        return "folypay-risk 风控服务 Dubbo 连通正常";
    }

}
