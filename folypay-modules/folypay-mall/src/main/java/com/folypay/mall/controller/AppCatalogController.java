package com.folypay.mall.controller;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.vo.app.AppCategoryVo;
import com.folypay.mall.domain.vo.app.AppGoodsVo;
import com.folypay.mall.domain.vo.app.AppHomeVo;
import com.folypay.mall.enums.LangEnum;
import com.folypay.mall.service.IAppCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 对客商品浏览接口(无需登录,网关白名单放行;内容语言由 lang 参数指定,缺省西班牙语)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/app")
public class AppCatalogController extends BaseController {

    private final IAppCatalogService appCatalogService;

    /**
     * 首页内容(轮播图/一级分类/热门商品/进行中的促销活动)
     */
    @GetMapping("/home")
    public R<AppHomeVo> home(@RequestParam(value = "lang", required = false, defaultValue = "es") String lang) {
        return R.ok(appCatalogService.queryHome(LangEnum.of(lang)));
    }

    /**
     * 启用的分类列表(含二级分类)
     */
    @GetMapping("/category/list")
    public R<List<AppCategoryVo>> categoryList(@RequestParam(value = "lang", required = false, defaultValue = "es") String lang) {
        return R.ok(appCatalogService.queryCategoryList(LangEnum.of(lang)));
    }

    /**
     * 分页浏览上架商品
     *
     * @param categoryId 分类ID,不传时浏览全部
     * @param keyword    商品名称关键字,匹配三种语言的商品名
     * @param orderBy    排序方式:priceAsc价格升序、priceDesc价格降序
     */
    @GetMapping("/goods/list")
    public R<PageResult<AppGoodsVo>> goodsList(@RequestParam(required = false) Long categoryId,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String orderBy,
                                               @RequestParam(value = "lang", required = false, defaultValue = "es") String lang,
                                               PageQuery pageQuery) {
        return R.ok(appCatalogService.queryGoodsPage(categoryId, keyword, orderBy, LangEnum.of(lang), pageQuery));
    }

    /**
     * 上架商品详情
     *
     * @param goodsId 商品ID
     */
    @GetMapping("/goods/{goodsId}")
    public R<AppGoodsVo> goods(@PathVariable Long goodsId,
                               @RequestParam(value = "lang", required = false, defaultValue = "es") String lang) {
        return R.ok(appCatalogService.queryGoods(goodsId, LangEnum.of(lang)));
    }

}
