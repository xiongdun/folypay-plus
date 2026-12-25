package com.folypay.credit.service.impl;

import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class InstallmentJourneyServiceImplVersionedTest {

    @Test
    void versionedApplyJourneyUsesMallUserIdForOwnership() {
        CreditApplyMapper applyMapper = Mockito.mock(CreditApplyMapper.class);
        LambdaCrudChainWrapper<CreditApply, CreditApplyVo> wrapper = Mockito.mock(LambdaCrudChainWrapper.class);
        when(applyMapper.lambda()).thenReturn(wrapper);
        when(wrapper.eq(any(), any())).thenReturn(wrapper);
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        apply.setMallOrderNo("MP1");
        apply.setCustomerId(100L);
        apply.setMallUserId(7L);
        apply.setProcessStatus("PENDING");
        apply.setBizStatus("APPLYING");
        when(wrapper.one()).thenReturn(apply);
        InstallmentJourneyServiceImpl service = new InstallmentJourneyServiceImpl(applyMapper,
            null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);

        RemoteCreditJourneyVo journey = service.getJourney("MP1", 7L);

        assertEquals("MP1", journey.getMallOrderNo());
        assertEquals("CA1", journey.getCreditApplyNo());
        assertEquals(7L, journey.getCustomerId());
        assertEquals(100L, journey.getCreditCustomerId());
        assertEquals("PENDING", journey.getProcessStatus());
    }

    @Test
    void journeyReturnsNullForOtherCustomer() {
        CreditApplyMapper applyMapper = Mockito.mock(CreditApplyMapper.class);
        LambdaCrudChainWrapper<CreditApply, CreditApplyVo> wrapper = Mockito.mock(LambdaCrudChainWrapper.class);
        when(applyMapper.lambda()).thenReturn(wrapper);
        when(wrapper.eq(any(), any())).thenReturn(wrapper);
        when(wrapper.one()).thenReturn(null);
        InstallmentJourneyServiceImpl service = new InstallmentJourneyServiceImpl(applyMapper,
            null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);

        assertNull(service.getJourney("MP1", 8L));
    }
}
