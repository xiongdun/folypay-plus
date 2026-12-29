package com.folypay.credit.admin;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.credit.admin.service.CreditAdminAccessLogService;
import com.folypay.credit.admin.service.CreditAdminCommandExecutor;
import com.folypay.credit.admin.service.CreditIntakeAdminService;
import com.folypay.credit.admin.service.CreditPayloadSummaryService;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditCustomerVo;
import com.folypay.credit.mapper.*;
import com.folypay.credit.service.impl.CreditRiskDecisionService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CreditIntakeAdminServiceTest {

    private CreditApplyMapper applyMapper;
    private CreditCustomerMapper customerMapper;
    private CreditIntakeAdminService service;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
            CreditCustomer.class);
        applyMapper = mock(CreditApplyMapper.class);
        customerMapper = mock(CreditCustomerMapper.class);
        service = new CreditIntakeAdminService(applyMapper, customerMapper,
            mock(CreditApplyPayloadMapper.class), mock(CreditCustomerConsentMapper.class),
            mock(FlowNodeLogMapper.class), mock(CreditOutboxEventMapper.class),
            mock(CreditAdminCommandExecutor.class), mock(CreditAdminAccessLogService.class),
            mock(CreditPayloadSummaryService.class), mock(CreditRiskDecisionService.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void intakePageProjectsCustomerNameNextToCustomerIdWithSensitiveMaskingPermission() throws Exception {
        CreditApplyVo apply = new CreditApplyVo();
        apply.setApplyId(100L);
        apply.setCustomerId(5L);
        Page<CreditApplyVo> page = new Page<>(1, 10);
        page.setRecords(List.of(apply));
        page.setTotal(1);
        when(applyMapper.selectAdminPage(any(Page.class), any())).thenReturn(page);
        CreditCustomerVo customer = new CreditCustomerVo();
        customer.setApplyId(100L);
        customer.setCustomerName("Juan Perez");
        when(customerMapper.selectAdminList(any())).thenReturn(List.of(customer));

        CreditApplyVo row = service.page(new CreditApplyBo(), new PageQuery(10, 1)).getRows().iterator().next();

        assertEquals("Juan Perez", row.getCustomerName());
        Sensitive sensitive = CreditApplyVo.class.getDeclaredField("customerName").getAnnotation(Sensitive.class);
        assertEquals("credit:customer:sensitive", sensitive.perms()[0]);
    }
}
