package com.folypay.mall.controller;

import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.vo.app.AppStoreVo;
import com.folypay.mall.enums.LangEnum;
import com.folypay.mall.service.IAppStoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 对客门店接口(无需登录,网关白名单放行)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/store")
public class AppStoreController extends BaseController {

    private final IAppStoreService appStoreService;

    /**
     * 距离客户最近的启用门店
     *
     * @param latitude 客户纬度
     * @param longitude 客户经度
     */
    @GetMapping("/nearest")
    public R<AppStoreVo> nearest(@RequestParam BigDecimal latitude, @RequestParam BigDecimal longitude,
                                 @RequestParam(value = "lang", required = false, defaultValue = "es") String lang) {
        return R.ok(appStoreService.queryNearest(latitude, longitude, LangEnum.of(lang)));
    }

    /**
     * 启用的门店列表:提供坐标时按距离升序,否则可按城市或邮编筛选
     */
    @GetMapping("/list")
    public R<List<AppStoreVo>> list(@RequestParam(required = false) BigDecimal latitude,
                                    @RequestParam(required = false) BigDecimal longitude,
                                    @RequestParam(required = false) String municipality,
                                    @RequestParam(required = false) String postalCode,
                                    @RequestParam(value = "lang", required = false, defaultValue = "es") String lang) {
        return R.ok(appStoreService.queryList(latitude, longitude, municipality, postalCode, LangEnum.of(lang)));
    }

    /**
     * 启用门店的详情
     *
     * @param storeId 门店ID
     */
    @GetMapping("/{storeId}")
    public R<AppStoreVo> detail(@PathVariable Long storeId,
                                @RequestParam(value = "lang", required = false, defaultValue = "es") String lang) {
        return R.ok(appStoreService.queryById(storeId, LangEnum.of(lang)));
    }

}
