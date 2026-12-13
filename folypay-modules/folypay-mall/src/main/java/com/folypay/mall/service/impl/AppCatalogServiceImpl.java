package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.core.ContentLang;
import com.folypay.mall.domain.MallCategory;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.vo.MallCategoryVo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.domain.vo.MallPromotionVo;
import com.folypay.mall.domain.vo.app.AppCategoryVo;
import com.folypay.mall.domain.vo.app.AppGoodsVo;
import com.folypay.mall.domain.vo.app.AppHomeVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.enums.LangEnum;
import com.folypay.mall.mapper.MallCategoryMapper;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.service.IAppCatalogService;
import com.folypay.mall.service.IMallBannerService;
import com.folypay.mall.service.IMallPromotionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 对客商品浏览Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@Service
public class AppCatalogServiceImpl implements IAppCatalogService {

    /**
     * 首页热门商品数量上限
     */
    static final int HOT_GOODS_LIMIT = 10;

    private static final long ROOT_PARENT_ID = 0L;
    private static final String ORDER_PRICE_ASC = "priceAsc";
    private static final String ORDER_PRICE_DESC = "priceDesc";

    private final MallGoodsMapper goodsMapper;
    private final MallCategoryMapper categoryMapper;
    private final IMallBannerService bannerService;
    private final IMallPromotionService promotionService;

    /**
     * 查询首页内容
     *
     * @param lang 客户语言
     * @return 首页内容
     */
    @Override
    public AppHomeVo queryHome(LangEnum lang) {
        Map<Long, MallCategoryVo> categoryMap = queryEnabledCategoryMap();

        AppHomeVo home = new AppHomeVo();
        home.setBanners(bannerService.queryEnabledList().stream().map(vo -> {
            AppHomeVo.AppBannerVo banner = new AppHomeVo.AppBannerVo();
            banner.setBannerId(vo.getBannerId());
            banner.setTitle(ContentLang.resolve(lang, vo.getTitleEs(), vo.getTitleZh(), vo.getTitleEn()));
            banner.setImageOssId(vo.getImageOssId());
            banner.setTargetType(vo.getTargetType());
            banner.setTargetValue(vo.getTargetValue());
            return banner;
        }).toList());
        home.setCategories(categoryMap.values().stream()
            .filter(vo -> vo.getParentId() != null && vo.getParentId() == ROOT_PARENT_ID)
            .map(vo -> toAppCategory(vo, lang))
            .toList());
        home.setHotGoods(goodsMapper.selectVoList(QueryBuilder.lambda(MallGoods.class)
                .eq(true, MallGoods::getStatus, GoodsStatusEnum.ON_SHELF.getCode())
                .eq(true, MallGoods::getIsHot, "1")
                .orderByAsc(MallGoods::getSortOrder)
                .orderByDesc(MallGoods::getGoodsId)
                .build()).stream()
            .limit(HOT_GOODS_LIMIT)
            .map(vo -> toAppGoods(vo, lang, categoryMap.get(vo.getCategoryId())))
            .toList());
        home.setPromotions(promotionService.queryOngoingList().stream().map(promotion -> {
            AppHomeVo.AppPromotionVo appPromotion = new AppHomeVo.AppPromotionVo();
            appPromotion.setPromotionId(promotion.getPromotionId());
            appPromotion.setTitle(ContentLang.resolve(lang, promotion.getTitleEs(), promotion.getTitleZh(), promotion.getTitleEn()));
            appPromotion.setDescription(ContentLang.resolve(lang, promotion.getDescriptionEs(), promotion.getDescriptionZh(), promotion.getDescriptionEn()));
            appPromotion.setCoverOssId(promotion.getCoverOssId());
            appPromotion.setStartTime(promotion.getStartTime());
            appPromotion.setEndTime(promotion.getEndTime());
            appPromotion.setGoods(queryOnShelfGoodsByIds(promotion.getGoodsIds(), lang, categoryMap));
            return appPromotion;
        }).toList());
        return home;
    }

    /**
     * 查询启用的分类
     *
     * @param lang 客户语言
     * @return 分类列表
     */
    @Override
    public List<AppCategoryVo> queryCategoryList(LangEnum lang) {
        return queryEnabledCategoryMap().values().stream().map(vo -> toAppCategory(vo, lang)).toList();
    }

    /**
     * 分页浏览上架商品
     *
     * @param categoryId 分类ID
     * @param keyword    商品名称关键字
     * @param orderBy    排序方式
     * @param lang       客户语言
     * @param pageQuery  分页参数
     * @return 商品分页列表
     */
    @Override
    public PageResult<AppGoodsVo> queryGoodsPage(Long categoryId, String keyword, String orderBy, LangEnum lang, PageQuery pageQuery) {
        Map<Long, MallCategoryVo> categoryMap = queryEnabledCategoryMap();
        boolean priceAsc = ORDER_PRICE_ASC.equals(orderBy);
        boolean priceDesc = ORDER_PRICE_DESC.equals(orderBy);
        boolean hasKeyword = StringUtils.isNotBlank(keyword);
        String pattern = hasKeyword ? keyword.trim() : null;
        LambdaQueryWrapper<MallGoods> wrapper = QueryBuilder.lambda(MallGoods.class)
            .eq(true, MallGoods::getStatus, GoodsStatusEnum.ON_SHELF.getCode())
            .in(categoryId != null, MallGoods::getCategoryId, resolveCategoryIds(categoryId))
            // 关键字匹配三种语言的商品名,任一语言命中即返回
            .and(hasKeyword, w -> w.like(MallGoods::getNameEs, pattern)
                .or().like(MallGoods::getNameZh, pattern)
                .or().like(MallGoods::getNameEn, pattern))
            .orderByAsc(!priceAsc && !priceDesc, MallGoods::getSortOrder)
            .orderByAsc(priceAsc, MallGoods::getPrice)
            .orderByDesc(priceDesc, MallGoods::getPrice)
            .orderByDesc(MallGoods::getGoodsId)
            .build();
        Page<MallGoodsVo> result = goodsMapper.selectVoPage(pageQuery.build(), wrapper);
        List<AppGoodsVo> records = result.getRecords().stream()
            .map(vo -> toAppGoods(vo, lang, categoryMap.get(vo.getCategoryId())))
            .toList();
        return PageResult.build(records, result.getTotal());
    }

    /**
     * 查询上架商品详情
     *
     * @param goodsId 商品ID
     * @param lang    客户语言
     * @return 商品详情
     */
    @Override
    public AppGoodsVo queryGoods(Long goodsId, LangEnum lang) {
        MallGoodsVo goods = goodsMapper.selectVoById(goodsId);
        if (goods == null || !GoodsStatusEnum.ON_SHELF.getCode().equals(goods.getStatus())) {
            throw new ServiceException("商品不存在或已下架");
        }
        MallCategoryVo category = goods.getCategoryId() == null ? null : categoryMapper.selectVoById(goods.getCategoryId());
        return toAppGoods(goods, lang, category);
    }

    /**
     * 解析分类查询范围:分类自身加上其全部二级分类
     *
     * @param categoryId 分类ID
     * @return 分类ID列表,分类ID为空时返回空列表
     */
    List<Long> resolveCategoryIds(Long categoryId) {
        if (categoryId == null) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        ids.add(categoryId);
        categoryMapper.lambda()
            .select(MallCategory::getCategoryId)
            .eq(true, MallCategory::getParentId, categoryId)
            .list()
            .forEach(child -> ids.add(child.getCategoryId()));
        return ids;
    }

    /**
     * 按商品ID查询已上架的商品
     */
    private List<AppGoodsVo> queryOnShelfGoodsByIds(List<Long> goodsIds, LangEnum lang, Map<Long, MallCategoryVo> categoryMap) {
        if (goodsIds == null || goodsIds.isEmpty()) {
            return List.of();
        }
        return goodsMapper.selectVoList(QueryBuilder.lambda(MallGoods.class)
                .in(true, MallGoods::getGoodsId, goodsIds)
                .eq(true, MallGoods::getStatus, GoodsStatusEnum.ON_SHELF.getCode())
                .build()).stream()
            .map(vo -> toAppGoods(vo, lang, categoryMap.get(vo.getCategoryId())))
            .toList();
    }

    private Map<Long, MallCategoryVo> queryEnabledCategoryMap() {
        return categoryMapper.selectVoList(QueryBuilder.lambda(MallCategory.class)
                .eq(true, MallCategory::getStatus, EnableStatusEnum.ENABLE.getCode())
                .orderByAsc(MallCategory::getParentId)
                .orderByAsc(MallCategory::getSortOrder)
                .build()).stream()
            .collect(Collectors.toMap(MallCategoryVo::getCategoryId, Function.identity(), (first, second) -> first));
    }

    private AppCategoryVo toAppCategory(MallCategoryVo vo, LangEnum lang) {
        AppCategoryVo category = new AppCategoryVo();
        category.setCategoryId(vo.getCategoryId());
        category.setParentId(vo.getParentId());
        category.setName(ContentLang.resolve(lang, vo.getNameEs(), vo.getNameZh(), vo.getNameEn()));
        category.setIconOssId(vo.getIconOssId());
        category.setSortOrder(vo.getSortOrder());
        return category;
    }

    private AppGoodsVo toAppGoods(MallGoodsVo vo, LangEnum lang, MallCategoryVo category) {
        AppGoodsVo goods = new AppGoodsVo();
        goods.setGoodsId(vo.getGoodsId());
        goods.setCategoryId(vo.getCategoryId());
        goods.setCategoryName(category == null ? null
            : ContentLang.resolve(lang, category.getNameEs(), category.getNameZh(), category.getNameEn()));
        goods.setName(ContentLang.resolve(lang, vo.getNameEs(), vo.getNameZh(), vo.getNameEn()));
        goods.setDescription(ContentLang.resolve(lang, vo.getDescriptionEs(), vo.getDescriptionZh(), vo.getDescriptionEn()));
        goods.setPrice(vo.getPrice());
        goods.setOriginalPrice(vo.getOriginalPrice());
        goods.setCurrency(vo.getCurrency());
        goods.setInStock(vo.getStockQuantity() != null && vo.getStockQuantity() > 0);
        goods.setBrand(vo.getBrand());
        goods.setModel(vo.getModel());
        goods.setWarrantyMonths(vo.getWarrantyMonths());
        goods.setCoverOssId(vo.getCoverOssId());
        goods.setImageOssIds(vo.getImageOssIds());
        return goods;
    }

}
