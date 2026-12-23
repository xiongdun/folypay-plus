package com.folypay.credit;

import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.common.core.exception.ServiceException;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
    void testOnShelfRejectsIncompleteConfiguration() {
        CreditProduct product = new CreditProduct();
        product.setProductId(1L);
        product.setBizStatus(ProductStatusEnum.DRAFT.getCode());
        when(productMapper.selectAdminEntityById(1L)).thenReturn(product);
        ServiceException error = assertThrows(ServiceException.class, () -> productService.onShelf(1L, null));
        assertTrue(error.getMessage().contains("缺少"));
        verify(productMapper, never()).lambdaUpdate();
    }

    @Test
    void testOffShelfRejectsDraftState() {
        CreditProduct product = new CreditProduct();
        product.setProductId(1L);
        product.setBizStatus(ProductStatusEnum.DRAFT.getCode());
        when(productMapper.selectAdminEntityById(1L)).thenReturn(product);
        assertThrows(ServiceException.class, () -> productService.offShelf(1L, null));
        verify(productMapper, never()).lambdaUpdate();
    }

    @Test
    void testOnShelfPassesValidationAndReachesConditionalUpdate() {
        CreditProduct product = completeOnShelfProduct();
        when(productMapper.selectAdminEntityById(1L)).thenReturn(product);
        when(productMapper.lambdaUpdate()).thenThrow(new IllegalStateException("UPDATE_REACHED"));
        IllegalStateException reached = assertThrows(IllegalStateException.class,
            () -> productService.onShelf(1L, product.getUpdateTime().toString()));
        assertEquals("UPDATE_REACHED", reached.getMessage());
        verify(productMapper).lambdaUpdate();
    }

    @Test
    void testLifecycleRejectsStaleVersionAndInvalidTransition() {
        CreditProduct product = completeOnShelfProduct();
        when(productMapper.selectAdminEntityById(1L)).thenReturn(product);
        assertThrows(ServiceException.class, () -> productService.onShelf(1L, "1999-01-01T00:00:00"));
        product.setBizStatus(ProductStatusEnum.ON_SHELF.getCode());
        assertThrows(ServiceException.class, () -> productService.onShelf(1L, null));
        verify(productMapper, never()).lambdaUpdate();
    }

    @Test
    void testArchiveOnlyAllowsDraftOrOffShelfAndKeepsRowForHistory() {
        CreditProduct product = completeOnShelfProduct();
        product.setBizStatus(ProductStatusEnum.OFF_SHELF.getCode());
        when(productMapper.selectAdminEntityById(1L)).thenReturn(product);
        when(productMapper.lambdaUpdate()).thenThrow(new IllegalStateException("UPDATE_REACHED"));
        IllegalStateException reached = assertThrows(IllegalStateException.class,
            () -> productService.archive(1L, product.getUpdateTime().toString()));
        assertEquals("UPDATE_REACHED", reached.getMessage());
        verify(productMapper).lambdaUpdate();
        verify(productMapper, never()).deleteById(org.mockito.ArgumentMatchers.anyLong());
    }

    private static CreditProduct completeOnShelfProduct() {
        CreditProduct product = new CreditProduct();
        product.setProductId(1L);
        product.setBizStatus(ProductStatusEnum.DRAFT.getCode());
        product.setCurrency("MXN");
        product.setCreditMode("REVOLVING");
        product.setMinAmount(new java.math.BigDecimal("100"));
        product.setMaxAmount(new java.math.BigDecimal("1000"));
        product.setMinTerm(1);
        product.setMaxTerm(12);
        product.setInterestRate(new java.math.BigDecimal("0.12"));
        product.setCatRate(new java.math.BigDecimal("0.18"));
        product.setOverdueRate(new java.math.BigDecimal("0.20"));
        product.setTaxRate(new java.math.BigDecimal("0.16"));
        product.setRepayMethod("EQUAL_INSTALLMENT");
        product.setSupportChannels("SPEI,OXXO,CARD");
        product.setUpdateTime(java.time.LocalDateTime.of(2026, 12, 20, 10, 0));
        return product;
    }

    @Test
    void testLegacyOffShelfStillUsesDedicatedTransitionNotGenericEntityUpdate() {
        // 旧方法保留兼容签名，但同样必须经过领域状态机与配置校验，不再直接 updateById 改状态。
        CreditProduct product = new CreditProduct();
        product.setProductId(1L);
        product.setBizStatus(ProductStatusEnum.ON_SHELF.getCode());
        when(productMapper.selectAdminEntityById(1L)).thenReturn(product);
        when(productMapper.lambdaUpdate()).thenThrow(new IllegalStateException("UPDATE_REACHED"));
        IllegalStateException reached = assertThrows(IllegalStateException.class, () -> productService.offShelf(1L));
        assertEquals("UPDATE_REACHED", reached.getMessage());
        verify(productMapper).lambdaUpdate();
        verify(productMapper, never()).updateById(any(CreditProduct.class));
    }

}
