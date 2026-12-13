package com.folypay.mall;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.mall.domain.MallCategory;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.bo.MallCategoryBo;
import com.folypay.mall.domain.vo.MallCategoryVo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.mapper.MallCategoryMapper;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.service.impl.MallCategoryServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 商品分类单元测试(两级层级校验/删除前校验)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class MallCategoryServiceImplTest {

    @Mock
    private MallCategoryMapper categoryMapper;

    @Mock
    private MallGoodsMapper goodsMapper;

    @Mock
    private LambdaCrudChainWrapper<MallCategory, MallCategoryVo> categoryWrapper;

    @Mock
    private LambdaCrudChainWrapper<MallGoods, MallGoodsVo> goodsWrapper;

    @InjectMocks
    private MallCategoryServiceImpl categoryService;

    private MallCategory parent(long parentId) {
        MallCategory parent = new MallCategory();
        parent.setParentId(parentId);
        return parent;
    }

    @Test
    void testInsert_WhenParentIsSecondLevel_ThenReject() {
        // 上级分类本身是二级分类,在其下新增会成为第三级
        when(categoryMapper.selectById(5L)).thenReturn(parent(3L));
        MallCategoryBo bo = new MallCategoryBo();
        bo.setParentId(5L);
        ServiceException ex = assertThrows(ServiceException.class, () -> categoryService.insertByBo(bo));
        assertTrue(ex.getMessage().contains("最多两级"));
        verify(categoryMapper, never()).insert(any(MallCategory.class));
    }

    @Test
    void testInsert_WhenParentNotFound_ThenReject() {
        when(categoryMapper.selectById(9L)).thenReturn(null);
        MallCategoryBo bo = new MallCategoryBo();
        bo.setParentId(9L);
        ServiceException ex = assertThrows(ServiceException.class, () -> categoryService.insertByBo(bo));
        assertEquals("上级分类不存在", ex.getMessage());
    }

    @Test
    void testUpdate_WhenTopLevelHasChildren_ThenCannotBecomeSecondLevel() {
        MallCategoryBo bo = new MallCategoryBo();
        bo.setCategoryId(3L);
        bo.setParentId(1L);
        when(categoryMapper.selectById(1L)).thenReturn(parent(0L));
        when(categoryMapper.lambda()).thenReturn(categoryWrapper);
        when(categoryWrapper.eq(any(), any())).thenReturn(categoryWrapper);
        when(categoryWrapper.exists()).thenReturn(true);
        ServiceException ex = assertThrows(ServiceException.class, () -> categoryService.updateByBo(bo));
        assertTrue(ex.getMessage().contains("最多两级"));
    }

    @Test
    void testDelete_WhenNoChildrenAndNoGoods_ThenDeleted() {
        when(categoryMapper.lambda()).thenReturn(categoryWrapper);
        when(categoryWrapper.eq(any(), any())).thenReturn(categoryWrapper);
        when(categoryWrapper.exists()).thenReturn(false);
        when(goodsMapper.lambda()).thenReturn(goodsWrapper);
        when(goodsWrapper.eq(any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.exists()).thenReturn(false);
        when(categoryMapper.deleteByIds(List.of(1L))).thenReturn(1);

        assertTrue(categoryService.deleteWithValidByIds(List.of(1L), true));
    }

    @Test
    void testDelete_WhenHasChildren_ThenReject() {
        when(categoryMapper.lambda()).thenReturn(categoryWrapper);
        when(categoryWrapper.eq(any(), any())).thenReturn(categoryWrapper);
        when(categoryWrapper.exists()).thenReturn(true);

        ServiceException ex = assertThrows(ServiceException.class,
            () -> categoryService.deleteWithValidByIds(List.of(1L), true));
        assertEquals("删除失败,该分类下存在二级分类", ex.getMessage());
        verify(categoryMapper, never()).deleteByIds(any());
    }

    @Test
    void testDelete_WhenHasGoods_ThenReject() {
        when(categoryMapper.lambda()).thenReturn(categoryWrapper);
        when(categoryWrapper.eq(any(), any())).thenReturn(categoryWrapper);
        when(categoryWrapper.exists()).thenReturn(false);
        when(goodsMapper.lambda()).thenReturn(goodsWrapper);
        when(goodsWrapper.eq(any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.exists()).thenReturn(true);

        ServiceException ex = assertThrows(ServiceException.class,
            () -> categoryService.deleteWithValidByIds(List.of(1L), true));
        assertEquals("删除失败,该分类下存在商品", ex.getMessage());
        verify(categoryMapper, never()).deleteByIds(any());
    }

}
