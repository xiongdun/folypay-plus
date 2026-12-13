package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.service.impl.CreditApplyServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 授信申请单元测试(审批状态机/生成合同开额度)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class CreditApplyServiceImplTest {

    @Mock
    private CreditApplyMapper applyMapper;

    @Mock
    private CreditContractMapper contractMapper;

    @Mock
    private CreditLineMapper lineMapper;

    @Mock
    private CreditProductMapper productMapper;

    @InjectMocks
    private CreditApplyServiceImpl applyService;

    private CreditApply buildApply(String bizStatus) {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyAmount(new BigDecimal("5000"));
        apply.setCurrency("MXN");
        apply.setCustomerId(11L);
        apply.setProductId(22L);
        apply.setBizStatus(bizStatus);
        return apply;
    }

    @Test
    void testApprove_GenerateContractAndLine() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditProduct product = new CreditProduct();
        product.setInterestRate(new BigDecimal("0.18"));
        product.setCatRate(new BigDecimal("0.25"));
        when(productMapper.selectById(22L)).thenReturn(product);

        CreditApplyBo bo = new CreditApplyBo();
        bo.setApplyId(1L);
        bo.setApprover("admin");
        applyService.approve(bo);

        assertEquals(GrantBizStatusEnum.EFFECTIVE.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.SUCCESS.getCode(), apply.getProcessStatus());
        verify(contractMapper).insert(any(CreditContract.class));
        verify(lineMapper).insert(any(CreditLine.class));
    }

    @Test
    void testApprove_WhenNotApplying() {
        CreditApply apply = buildApply(GrantBizStatusEnum.REJECTED.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditApplyBo bo = new CreditApplyBo();
        bo.setApplyId(1L);
        assertThrows(ServiceException.class, () -> applyService.approve(bo));
    }

    @Test
    void testReject() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditApplyBo bo = new CreditApplyBo();
        bo.setApplyId(1L);
        applyService.reject(bo);
        assertEquals(GrantBizStatusEnum.REJECTED.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.SUCCESS.getCode(), apply.getProcessStatus());
    }

}
