package com.folypay.mall.config.properties;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 商城分期配置绑定测试。
 */
class MallInstallmentPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class))
        .withUserConfiguration(MallInstallmentProperties.class);

    @Test
    void journeyIsDisabledByDefaultAndBindsExplicitEnablement() {
        contextRunner.run(context -> assertThat(context.getBean(MallInstallmentProperties.class)
            .getJourney().isEnabled()).isFalse());
        contextRunner.withPropertyValues("mall.installment.journey.enabled=true").run(context ->
            assertThat(context.getBean(MallInstallmentProperties.class).getJourney().isEnabled()).isTrue());
    }
}
