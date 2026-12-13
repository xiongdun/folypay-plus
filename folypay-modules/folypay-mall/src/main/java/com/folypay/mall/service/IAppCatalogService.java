package com.folypay.mall.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.domain.vo.app.AppCategoryVo;
import com.folypay.mall.domain.vo.app.AppGoodsVo;
import com.folypay.mall.domain.vo.app.AppHomeVo;
import com.folypay.mall.enums.LangEnum;

import java.util.List;

/**
 * 对客商品浏览Service接口(首页内容/分类/商品浏览,内容按客户语言解析)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IAppCatalogService {

    /**
     * 查询首页内容:启用的轮播图、启用的一级分类、上架的热门商品、进行中的促销活动
     *
     * @param lang 客户语言
     * @return 首页内容
     */
    AppHomeVo queryHome(LangEnum lang);

    /**
     * 查询启用的分类(含二级分类),一级分类在前
     *
     * @param lang 客户语言
     * @return 分类列表
     */
    List<AppCategoryVo> queryCategoryList(LangEnum lang);

    /**
     * 分页浏览上架商品,浏览一级分类时包含其全部二级分类下的商品
     *
     * @param categoryId 分类ID,为空时浏览全部上架商品
     * @param keyword    商品名称关键字,匹配三种语言的商品名,可为空
     * @param orderBy    排序方式:priceAsc价格升序、priceDesc价格降序,其他为默认排序
     * @param lang       客户语言
     * @param pageQuery  分页参数
     * @return 商品分页列表
     */
    PageResult<AppGoodsVo> queryGoodsPage(Long categoryId, String keyword, String orderBy, LangEnum lang, PageQuery pageQuery);

    /**
     * 查询上架商品详情
     *
     * @param goodsId 商品ID
     * @param lang    客户语言
     * @return 商品详情,库存为零时标记为无货
     */
    AppGoodsVo queryGoods(Long goodsId, LangEnum lang);
}
