package com.folypay.credit.core.impl;

import com.folypay.credit.core.BuroService;
import com.folypay.credit.core.PaymentService;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.liteflow.disburse.PaymentComponent;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/** 支付、征信和风控本地 Mock 的生产 Profile 隔离回归。 */
class NonProductionImplementationProfileTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withUserConfiguration(MockPaymentServiceImpl.class, MockBuroServiceImpl.class, MockRiskServiceImpl.class,
            PaymentComponent.class)
        .withPropertyValues("risk.client.mode=mock");

    @Test
    void nonProductionMayExplicitlyUseLocalMocks() {
        contextRunner.withInitializer(context -> context.getEnvironment().setActiveProfiles("test"))
            .withPropertyValues("credit.payment.mock.enabled=true")
            .run(context -> {
                assertThat(context).hasSingleBean(MockPaymentServiceImpl.class);
                assertThat(context).hasSingleBean(MockBuroServiceImpl.class);
                assertThat(context).hasSingleBean(MockRiskServiceImpl.class);
                assertThat(context).hasSingleBean(PaymentComponent.class);
            });
    }

    @Test
    void legacyPaymentNodeIsAbsentWithoutExplicitMock() {
        new ApplicationContextRunner()
            .withUserConfiguration(MockPaymentServiceImpl.class, PaymentComponent.class)
            .run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context).doesNotHaveBean(PaymentService.class);
                assertThat(context).doesNotHaveBean(PaymentComponent.class);
            });
    }

    @Test
    void productionProfilesNeverLoadLocalMocks() {
        for (String profile : new String[]{"prod", "production"}) {
            contextRunner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues("credit.payment.mock.enabled=true")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(PaymentService.class);
                    assertThat(context).doesNotHaveBean(BuroService.class);
                    assertThat(context).doesNotHaveBean(RiskService.class);
                    assertThat(context).doesNotHaveBean(MockPaymentServiceImpl.class);
                    assertThat(context).doesNotHaveBean(MockBuroServiceImpl.class);
                    assertThat(context).doesNotHaveBean(MockRiskServiceImpl.class);
                    assertThat(context).doesNotHaveBean(PaymentComponent.class);
                });
        }
    }
}
