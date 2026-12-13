package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.core.ContentLang;
import com.folypay.mall.domain.MallCategory;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.vo.MallCategoryVo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.domain.vo.app.AppGoodsVo;
import com.folypay.mall.domain.vo.app.AppHomeVo;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.enums.LangEnum;
import com.folypay.mall.mapper.MallCategoryMapper;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.service.IMallBannerService;
import com.folypay.mall.service.IMallPromotionService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;

/**
 * 对客商品浏览单元测试(多语言解析/首页热门商品/分类浏览条件/商品详情)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class AppCatalogServiceImplTest {

    @BeforeAll
    static void initTableInfo() {
        // 查询条件按实体字段解析列名,需要先初始化表元数据
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, MallGoods.class);
        TableInfoHelper.initTableInfo(assistant, MallCategory.class);
    }

    @Mock
    private MallGoodsMapper goodsMapper;

    @Mock
    private MallCategoryMapper categoryMapper;

    @Mock
    private IMallBannerService bannerService;

    @Mock
    private IMallPromotionService promotionService;

    @Mock
    private LambdaCrudChainWrapper<MallCategory, MallCategoryVo> categoryWrapper;

    @InjectMocks
    private AppCatalogServiceImpl appCatalogService;

    private MallGoodsVo goods(long id, String status, boolean hot) {
        MallGoodsVo vo = new MallGoodsVo();
        vo.setGoodsId(id);
        vo.setCategoryId(1L);
        vo.setNameEs("Teléfono " + id);
        vo.setNameZh("手机 " + id);
        vo.setStatus(status);
        vo.setIsHot(hot ? "1" : "0");
        vo.setStockQuantity(5);
        return vo;
    }

    @Test
    void testContentLang_AllLanguagesAndFallback() {
        assertEquals("uno", ContentLang.resolve(LangEnum.ES, "uno", "一", "one"));
        assertEquals("一", ContentLang.resolve(LangEnum.ZH, "uno", "一", "one"));
        assertEquals("one", ContentLang.resolve(LangEnum.EN, "uno", "一", "one"));
        // 中文缺失时回落西班牙语
        assertEquals("uno", ContentLang.resolve(LangEnum.ZH, "uno", " ", "one"));
        // 缺省语言编码与未知编码都按西班牙语处理
        assertEquals(LangEnum.ES, LangEnum.of(null));
        assertEquals(LangEnum.ES, LangEnum.of("fr"));
        assertEquals(LangEnum.EN, LangEnum.of("EN"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void testQueryHome_HotGoodsLimitedToTen() {
        when(categoryMapper.selectVoList(any(Wrapper.class))).thenReturn(List.of());
        when(bannerService.queryEnabledList()).thenReturn(List.of());
        when(promotionService.queryOngoingList()).thenReturn(List.of());
        when(goodsMapper.selectVoList(any(Wrapper.class)))
            .thenReturn(Stream.iterate(1L, i -> i + 1).limit(12).map(i -> goods(i, GoodsStatusEnum.ON_SHELF.getCode(), true)).toList());

        AppHomeVo home = appCatalogService.queryHome(LangEnum.ZH);

        assertEquals(AppCatalogServiceImpl.HOT_GOODS_LIMIT, home.getHotGoods().size());
        ArgumentCaptor<Wrapper<MallGoods>> captor = ArgumentCaptor.forClass(Wrapper.class);
        org.mockito.Mockito.verify(goodsMapper).selectVoList(captor.capture());
        LambdaQueryWrapper<MallGoods> wrapper = (LambdaQueryWrapper<MallGoods>) captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("status"), "热门商品应限定上架状态: " + sql);
        assertTrue(sql.contains("is_hot"), "热门商品应限定热门标记: " + sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(GoodsStatusEnum.ON_SHELF.getCode()));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("1"));
        // 名称按客户语言解析
        assertEquals("手机 1", home.getHotGoods().get(0).getName());
    }

    @Test
    @SuppressWarnings("unchecked")
    void testQueryGoodsPage_TopLevelIncludesChildrenAndSortsByPrice() {
        when(categoryMapper.selectVoList(any(Wrapper.class))).thenReturn(List.of());
        MallCategory child = new MallCategory();
        child.setCategoryId(11L);
        MallCategory child2 = new MallCategory();
        child2.setCategoryId(12L);
        when(categoryMapper.lambda()).thenReturn(categoryWrapper);
        when(categoryWrapper.select(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<MallCategory, ?>>any()))
            .thenReturn(categoryWrapper);
        when(categoryWrapper.eq(anyBoolean(), any(), any())).thenReturn(categoryWrapper);
        when(categoryWrapper.list()).thenReturn(List.of(child, child2));
        when(goodsMapper.selectVoPage(any(), any(Wrapper.class))).thenReturn(new Page<>(1, 10));

        appCatalogService.queryGoodsPage(1L, null, "priceAsc", LangEnum.ES, new PageQuery());

        ArgumentCaptor<Wrapper<MallGoods>> captor = ArgumentCaptor.forClass(Wrapper.class);
        org.mockito.Mockito.verify(goodsMapper).selectVoPage(any(), captor.capture());
        LambdaQueryWrapper<MallGoods> wrapper = (LambdaQueryWrapper<MallGoods>) captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("category_id IN"), "应按分类范围过滤: " + sql);
        assertTrue(sql.contains("ORDER BY price ASC"), "应按价格升序: " + sql);
        // 一级分类自身与其全部二级分类都在查询范围内
        assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of(1L, 11L, 12L)));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(GoodsStatusEnum.ON_SHELF.getCode()));
    }

    @Test
    void testQueryGoods_OffShelfOrMissing_ThenUnavailable() {
        when(goodsMapper.selectVoById(9L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> appCatalogService.queryGoods(9L, LangEnum.ES));

        when(goodsMapper.selectVoById(10L)).thenReturn(goods(10L, GoodsStatusEnum.OFF_SHELF.getCode(), false));
        assertThrows(ServiceException.class, () -> appCatalogService.queryGoods(10L, LangEnum.ES));
    }

    @Test
    void testQueryGoods_ZeroStock_MarkedOutOfStock() {
        MallGoodsVo vo = goods(11L, GoodsStatusEnum.ON_SHELF.getCode(), false);
        vo.setStockQuantity(0);
        when(goodsMapper.selectVoById(11L)).thenReturn(vo);
        MallCategoryVo category = new MallCategoryVo();
        category.setCategoryId(1L);
        category.setNameEs("Celulares");
        when(categoryMapper.selectVoById(1L)).thenReturn(category);

        AppGoodsVo result = appCatalogService.queryGoods(11L, LangEnum.ES);

        assertFalse(result.getInStock());
        assertEquals("Celulares", result.getCategoryName());
        assertEquals("Teléfono 11", result.getName());
    }

    @Test
    void testQueryGoodsPage_ReturnsPageResult() {
        when(categoryMapper.selectVoList(any(Wrapper.class))).thenReturn(List.of());
        Page<MallGoodsVo> page = new Page<>(1, 10);
        page.setRecords(List.of(goods(1L, GoodsStatusEnum.ON_SHELF.getCode(), false)));
        page.setTotal(1);
        when(goodsMapper.selectVoPage(any(), any(Wrapper.class))).thenReturn(page);

        PageResult<AppGoodsVo> result = appCatalogService.queryGoodsPage(null, null, null, LangEnum.EN, new PageQuery());

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRows().size());
        assertTrue(result.getRows().iterator().next().getInStock());
    }

}
