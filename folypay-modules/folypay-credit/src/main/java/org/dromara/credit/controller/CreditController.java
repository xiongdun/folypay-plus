package org.dromara.credit.controller;

import org.dromara.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 信贷服务示例接口
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RestController
public class CreditController {

    /**
     * 健康检查(网关白名单放行, 用于验证服务存活)
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @GetMapping("/health")
    public R<String> health() {
        return R.ok("folypay-credit 信贷服务运行正常");
    }

}
