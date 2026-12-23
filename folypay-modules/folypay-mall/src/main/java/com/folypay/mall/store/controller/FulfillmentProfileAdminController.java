package com.folypay.mall.store.controller;

import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.purchase.domain.MallFulfillmentProfile;
import com.folypay.mall.purchase.service.FulfillmentProfileAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 履约配置版本查看、创建、启用和停用。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/store/workbench/fulfillment-profiles")
public class FulfillmentProfileAdminController extends BaseController {
    private final FulfillmentProfileAdminService service;

    @GetMapping
    public R<List<MallFulfillmentProfile>> list() { return R.ok(service.list()); }

    @PostMapping
    public R<MallFulfillmentProfile> create(@RequestBody MallFulfillmentProfile input) {
        return R.ok(service.createVersion(input));
    }

    @PostMapping("/{profileId}/enable")
    public R<MallFulfillmentProfile> enable(@PathVariable Long profileId) { return R.ok(service.enable(profileId)); }

    @PostMapping("/{profileId}/disable")
    public R<MallFulfillmentProfile> disable(@PathVariable Long profileId) { return R.ok(service.disable(profileId)); }
}
