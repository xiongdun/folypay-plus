package com.folypay.mall.controller;

import com.folypay.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商城服务示例接口
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RestController
public class MallController {

    /**
     * 健康检查(网关白名单放行, 用于验证服务存活)
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @GetMapping("/health")
    public R<String> health() {
        return R.ok("folypay-mall 商城服务运行正常");
    }

}
