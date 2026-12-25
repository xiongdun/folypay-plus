package com.folypay.credit.core.impl;

import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.identity.IdentityVerificationProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/** 身份Mock适配器仅在非生产Profile注册，是否启用由系统参数动态决定。 */
class IdentityVerificationProviderProfileTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(CreditIdentityProperties.class, MockIdentityVerificationProvider.class);

    @Test
    void nonProductionMockAdapterIsAvailableForDynamicSelection() {
        runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("test"))
            .run(context -> assertThat(context).hasSingleBean(IdentityVerificationProvider.class));
    }

    @Test
    void productionProfilesNeverLoadIdentityMock() {
        for (String profile : new String[]{"prod", "production"}) {
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .run(context -> assertThat(context).doesNotHaveBean(IdentityVerificationProvider.class));
        }
    }

    @Test
    void mockAdapterLoadingDoesNotDependOnLegacyProviderProperty() {
        runner.withPropertyValues("credit.identity.provider=kynect")
            .withInitializer(context -> context.getEnvironment().setActiveProfiles("test"))
            .run(context -> assertThat(context).hasSingleBean(IdentityVerificationProvider.class));
    }
}
