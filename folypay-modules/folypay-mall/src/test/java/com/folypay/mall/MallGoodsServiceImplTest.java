package com.folypay.mall;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.bo.MallGoodsBo;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.service.impl.MallGoodsServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 商品单元测试(保存前校验)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class MallGoodsServiceImplTest {

    @Mock
    private MallGoodsMapper goodsMapper;

    @InjectMocks
    private MallGoodsServiceImpl goodsService;

    private MallGoodsBo validBo() {
        MallGoodsBo bo = new MallGoodsBo();
        bo.setNameEs("iPhone 16");
        bo.setCategoryId(2L);
        bo.setPrice(new BigDecimal("12999.00"));
        bo.setStockQuantity(10);
        bo.setCoverOssId(100L);
        return bo;
    }

    @Test
    void testValidGoods_WhenNameEsMissing_ThenReject() {
        MallGoodsBo bo = validBo();
        bo.setNameEs(" ");
        ServiceException ex = assertThrows(ServiceException.class, () -> goodsService.insertByBo(bo));
        assertEquals("西班牙语商品名不能为空", ex.getMessage());
        verify(goodsMapper, never()).insert(any(MallGoods.class));
    }

    @Test
    void testValidGoods_WhenPriceNegative_ThenReject() {
        MallGoodsBo bo = validBo();
        bo.setPrice(new BigDecimal("-1"));
        ServiceException ex = assertThrows(ServiceException.class, () -> goodsService.insertByBo(bo));
        assertTrue(ex.getMessage().contains("售价"));
        verify(goodsMapper, never()).insert(any(MallGoods.class));
    }

    @Test
    void testValidGoods_WhenOriginalPriceLowerThanPrice_ThenReject() {
        MallGoodsBo bo = validBo();
        bo.setOriginalPrice(new BigDecimal("9999.00"));
        ServiceException ex = assertThrows(ServiceException.class, () -> goodsService.insertByBo(bo));
        assertEquals("划线价不能低于售价", ex.getMessage());
        verify(goodsMapper, never()).insert(any(MallGoods.class));
    }

    @Test
    void testValidGoods_WhenCoverMissing_ThenReject() {
        MallGoodsBo bo = validBo();
        bo.setCoverOssId(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> goodsService.insertByBo(bo));
        assertEquals("商品封面图不能为空", ex.getMessage());
    }

    @Test
    void testValidGoods_WhenStockNegative_ThenReject() {
        MallGoodsBo bo = validBo();
        bo.setStockQuantity(-1);
        ServiceException ex = assertThrows(ServiceException.class, () -> goodsService.insertByBo(bo));
        assertTrue(ex.getMessage().contains("库存数量"));
    }

}
