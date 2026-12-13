package com.folypay.credit;

import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.domain.vo.CustomerInfoVo;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.service.impl.CustomerInfoServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 自然人主档单元测试(证件号码复用/建档)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class CustomerInfoServiceImplTest {

    @Mock
    private CustomerInfoMapper customerInfoMapper;

    @Mock
    private LambdaCrudChainWrapper<CustomerInfo, CustomerInfoVo> wrapper;

    @InjectMocks
    private CustomerInfoServiceImpl customerInfoService;

    private void mockChain(CustomerInfo one) {
        when(customerInfoMapper.lambda()).thenReturn(wrapper);
        when(wrapper.eq(any(), any())).thenReturn(wrapper);
        when(wrapper.one()).thenReturn(one);
    }

    @Test
    void testReuseOrCreate_WhenExists() {
        CustomerInfo existing = new CustomerInfo();
        existing.setCustomerId(100L);
        existing.setDocumentNumber("INE123");
        mockChain(existing);
        CustomerBasicInfo basic = new CustomerBasicInfo();
        basic.setDocumentNumber("INE123");
        CustomerInfo result = customerInfoService.reuseOrCreate(basic);
        assertEquals(100L, result.getCustomerId());
        verify(customerInfoMapper, never()).insert(any(CustomerInfo.class));
    }

    @Test
    void testReuseOrCreate_WhenNotExists() {
        mockChain(null);
        CustomerBasicInfo basic = new CustomerBasicInfo();
        basic.setDocumentType("INE");
        basic.setDocumentNumber("INE123");
        basic.setCustomerName("Juan Perez");
        basic.setMobile("+525512345678");
        CustomerInfo result = customerInfoService.reuseOrCreate(basic);
        assertNotNull(result.getCustomerId());
        assertEquals("INE123", result.getDocumentNumber());
        ArgumentCaptor<CustomerInfo> captor = ArgumentCaptor.forClass(CustomerInfo.class);
        verify(customerInfoMapper).insert(captor.capture());
        assertEquals("Juan Perez", captor.getValue().getCustomerName());
        assertEquals("INE", captor.getValue().getDocumentType());
    }

}
