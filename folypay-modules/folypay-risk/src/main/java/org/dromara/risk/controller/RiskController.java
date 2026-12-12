package org.dromara.risk.controller;

import org.dromara.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 风控服务示例接口
 */
@RestController
public class RiskController {

    /**
     * 健康检查(网关白名单放行, 用于验证服务存活)
     */
    @GetMapping("/health")
    public R<String> health() {
        return R.ok("folypay-risk 风控服务运行正常");
    }

}
