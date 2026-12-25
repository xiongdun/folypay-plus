package com.folypay.credit.core.payment;

import com.folypay.credit.config.properties.CreditPaymentProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/** 支付Mock适配器仅在非生产Profile注册，是否启用由系统参数动态决定。 */
class MockPaymentChannelGatewayProfileTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(CreditPaymentProperties.class, MockPaymentChannelGateway.class, PaymentMockSwitch.class);

    @Test
    void nonProductionMockAdapterIsAvailableForDynamicSelection() {
        runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("test"))
            .run(context -> assertThat(context).hasSingleBean(PaymentChannelGateway.class));
    }

    @Test
    void productionProfilesNeverLoadPaymentMock() {
        for (String profile : new String[]{"prod", "production"}) {
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .run(context -> assertThat(context).doesNotHaveBean(PaymentChannelGateway.class));
        }
    }

    @Test
    void mockAdapterLoadingDoesNotDependOnLegacyMockProperty() {
        runner.withPropertyValues("credit.payment.mock.enabled=false")
            .withInitializer(context -> context.getEnvironment().setActiveProfiles("test"))
            .run(context -> assertThat(context).hasSingleBean(PaymentChannelGateway.class));
    }
}
