package com.folypay.credit;

import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.config.properties.CreditRiskStepUpProperties;
import com.folypay.credit.core.FraudSignalAssembler;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.identity.IdentityEvidenceStorage;
import com.folypay.credit.core.identity.IdentityMockSwitch;
import com.folypay.credit.core.identity.IdentityVerificationProvider;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyPayloadMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditBehaviorEventMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationResultMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.CreditRiskStepUpMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.CreditRiskStepUpService;
import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
import com.folypay.credit.service.impl.IdentityVerificationServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

/** 回归：风险快照工厂、身份验证与加验重评之间的可选查询依赖不得形成启动期循环。 */
class CreditBeanCycleContextTest {

    @Test
    void contextInitializesWithoutEagerIdentityVerificationCycle() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            JsonMapper jsonMapper = JsonMapper.builder().build();
            context.registerBean(JsonMapper.class, () -> jsonMapper);
            context.registerBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class));
            context.registerBean(CreditIdentityProperties.class, CreditIdentityProperties::new);
            context.registerBean(CreditRiskStepUpProperties.class, CreditRiskStepUpProperties::new);
            context.registerBean(IdentityMockSwitch.class, () -> mock(IdentityMockSwitch.class));
            context.registerBean(IdentityEvidenceStorage.class, () -> mock(IdentityEvidenceStorage.class));
            context.registerBean(IdentityVerificationProvider.class, () -> mock(IdentityVerificationProvider.class));

            registerMock(context, CustomerInfoMapper.class);
            registerMock(context, CreditCustomerMapper.class);
            registerMock(context, CreditCustomerDeviceMapper.class);
            registerMock(context, CreditBehaviorEventMapper.class);
            registerMock(context, CreditApplyMapper.class);
            registerMock(context, CreditApplyPayloadMapper.class);
            registerMock(context, CreditApplyVersionMapper.class);
            registerMock(context, CreditContractMapper.class);
            registerMock(context, CreditCustomerConsentMapper.class);
            registerMock(context, CreditIdentityVerificationMapper.class);
            registerMock(context, CreditIdentityVerificationResultMapper.class);
            registerMock(context, CreditLineMapper.class);
            registerMock(context, CreditOutboxEventMapper.class);
            registerMock(context, CreditProductMapper.class);
            registerMock(context, CreditRiskStepUpMapper.class);
            registerMock(context, LoanApplyMapper.class);
            registerMock(context, LoanContractMapper.class);
            registerMock(context, RepayScheduleMapper.class);

            context.register(FraudSignalAssembler.class, RiskDecisionRequestFactory.class,
                IdentityVerificationServiceImpl.class, CreditRiskStepUpService.class,
                CreditOutboxEventServiceImpl.class);
            context.refresh();

            assertNotNull(context.getBean(CreditOutboxEventServiceImpl.class));
            assertNotNull(context.getBean(IdentityVerificationServiceImpl.class));
            assertNotNull(context.getBean(CreditRiskStepUpService.class));
        }
    }

    private static <T> void registerMock(AnnotationConfigApplicationContext context, Class<T> type) {
        context.registerBean(type, () -> mock(type));
    }
}
