package com.folypay.credit;

import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.bo.CreditProductBo;
import com.folypay.credit.domain.vo.CreditProductVo;
import com.folypay.credit.enums.ProductStatusEnum;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.service.impl.CreditProductServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 信贷产品域单元测试(唯一校验/上下架状态机)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class CreditProductServiceImplTest {

    @Mock
    private CreditProductMapper productMapper;

    @Mock
    private LambdaCrudChainWrapper<CreditProduct, CreditProductVo> wrapper;

    @InjectMocks
    private CreditProductServiceImpl productService;

    private void mockChain(boolean exists) {
        when(productMapper.lambda()).thenReturn(wrapper);
        when(wrapper.eq(any(), any())).thenReturn(wrapper);
        when(wrapper.neIfPresent(any(), any())).thenReturn(wrapper);
        when(wrapper.exists()).thenReturn(exists);
    }

    @Test
    void testCheckProductCodeUnique_WhenUnique() {
        mockChain(false);
        CreditProductBo bo = new CreditProductBo();
        bo.setProductCode("CASH001");
        assertTrue(productService.checkProductCodeUnique(bo));
    }

    @Test
    void testCheckProductCodeUnique_WhenDuplicate() {
        mockChain(true);
        CreditProductBo bo = new CreditProductBo();
        bo.setProductCode("CASH001");
        assertFalse(productService.checkProductCodeUnique(bo));
    }

    @Test
    void testOnShelf() {
        productService.onShelf(1L);
        ArgumentCaptor<CreditProduct> captor = ArgumentCaptor.forClass(CreditProduct.class);
        verify(productMapper).updateById(captor.capture());
        assertEquals(ProductStatusEnum.ON_SHELF.getCode(), captor.getValue().getBizStatus());
    }

    @Test
    void testOffShelf() {
        productService.offShelf(1L);
        ArgumentCaptor<CreditProduct> captor = ArgumentCaptor.forClass(CreditProduct.class);
        verify(productMapper).updateById(captor.capture());
        assertEquals(ProductStatusEnum.OFF_SHELF.getCode(), captor.getValue().getBizStatus());
    }

}
