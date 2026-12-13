package org.dromara.credit;

import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import org.dromara.credit.domain.CreditCustomer;
import org.dromara.credit.domain.bo.CreditCustomerBo;
import org.dromara.credit.domain.vo.CreditCustomerVo;
import org.dromara.credit.enums.CustomerBizStatusEnum;
import org.dromara.credit.enums.ProcessStatusEnum;
import org.dromara.credit.mapper.CreditCustomerMapper;
import org.dromara.credit.service.impl.CreditCustomerServiceImpl;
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
 * 信贷客户域单元测试(唯一校验/CLABE格式/KYC状态机)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class CreditCustomerServiceImplTest {

    @Mock
    private CreditCustomerMapper customerMapper;

    @Mock
    private LambdaCrudChainWrapper<CreditCustomer, CreditCustomerVo> wrapper;

    @InjectMocks
    private CreditCustomerServiceImpl customerService;

    private void mockChain(boolean exists) {
        when(customerMapper.lambda()).thenReturn(wrapper);
        when(wrapper.eq(any(), any())).thenReturn(wrapper);
        when(wrapper.neIfPresent(any(), any())).thenReturn(wrapper);
        when(wrapper.exists()).thenReturn(exists);
    }

    @Test
    void testCheckCurpUnique_WhenDuplicate() {
        mockChain(true);
        CreditCustomerBo bo = new CreditCustomerBo();
        bo.setCurp("CURP12345678901234");
        assertFalse(customerService.checkCurpUnique(bo));
    }

    @Test
    void testInsertCustomer_WhenInvalidClabe() {
        mockChain(false);
        CreditCustomerBo bo = new CreditCustomerBo();
        bo.setCurp("CURP12345678901234");
        bo.setClabe("123");
        ServiceException ex = assertThrows(ServiceException.class, () -> customerService.insertCustomer(bo));
        assertTrue(ex.getMessage().contains("CLABE"));
    }

    @Test
    void testKycSuccess() {
        customerService.kycSuccess(1L);
        ArgumentCaptor<CreditCustomer> captor = ArgumentCaptor.forClass(CreditCustomer.class);
        verify(customerMapper).updateById(captor.capture());
        assertEquals(CustomerBizStatusEnum.NORMAL.getCode(), captor.getValue().getBizStatus());
        assertEquals(ProcessStatusEnum.SUCCESS.getCode(), captor.getValue().getProcessStatus());
    }

    @Test
    void testKycFail() {
        customerService.kycFail(1L);
        ArgumentCaptor<CreditCustomer> captor = ArgumentCaptor.forClass(CreditCustomer.class);
        verify(customerMapper).updateById(captor.capture());
        assertEquals(ProcessStatusEnum.FAIL.getCode(), captor.getValue().getProcessStatus());
    }

}
