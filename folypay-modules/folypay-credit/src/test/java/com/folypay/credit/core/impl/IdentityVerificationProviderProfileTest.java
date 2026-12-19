package com.folypay.credit.core.impl;

import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.identity.IdentityVerificationProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/** 身份Mock显式启停与生产Profile隔离。 */
class IdentityVerificationProviderProfileTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(CreditIdentityProperties.class, MockIdentityVerificationProvider.class)
        .withPropertyValues("credit.identity.provider=mock");

    @Test
    void nonProductionMockLoadsOnlyWhenExplicitlySelected() {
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
    void missingProviderSelectionDoesNotLoadMockByDefault() {
        runner.withPropertyValues("credit.identity.provider=unselected")
            .withInitializer(context -> context.getEnvironment().setActiveProfiles("test"))
            .run(context -> assertThat(context).doesNotHaveBean(IdentityVerificationProvider.class));
    }
}
