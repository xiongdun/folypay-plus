package com.folypay.mall.store.controller;

import com.folypay.common.core.domain.R;
import com.folypay.mall.purchase.service.StorePurchaseStatusService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 门店工作台查询客户到店成交流程的服务端状态。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/store/workbench/purchase-processes")
public class StorePurchaseStatusController {
    private final StorePurchaseStatusService statusService;

    @GetMapping("/{processNo}/status")
    public R<Map<String, Object>> status(@PathVariable String processNo) {
        return R.ok(statusService.status(processNo));
    }
}
