package com.folypay.credit.core;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.mapper.CreditProductMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstallmentProductResolverTest {

    @Mock
    private CreditProductMapper productMapper;

    private InstallmentProductResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new InstallmentProductResolver(productMapper);
    }

    @Test
    void resolveReturnsLatestOnShelfInstallmentProductFromDatabase() {
        CreditProduct product = new CreditProduct();
        product.setProductId(501L);
        when(productMapper.selectOne(any())).thenReturn(product);

        CreditProduct result = resolver.resolve("MXN", new BigDecimal("16999"), 12);

        assertSame(product, result);
    }

    @Test
    void resolveDefaultsCurrencyAndRejectsMissingProduct() {
        when(productMapper.selectOne(any())).thenReturn(null);

        ServiceException error = assertThrows(ServiceException.class,
            () -> resolver.resolve(null, new BigDecimal("16999"), 12));

        assertTrue(error.getMessage().contains("消费分期授信产品"));
    }

    @Test
    void resolveRejectsInvalidAmountOrTermBeforeQuerying() {
        assertThrows(ServiceException.class, () -> resolver.resolve("MXN", BigDecimal.ZERO, 12));
        assertThrows(ServiceException.class, () -> resolver.resolve("MXN", new BigDecimal("1000"), 0));
        verifyNoInteractions(productMapper);
    }
}
