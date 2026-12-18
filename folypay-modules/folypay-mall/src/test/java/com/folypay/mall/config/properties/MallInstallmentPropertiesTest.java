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
    void productIdBindsFromConfiguration() {
        contextRunner.withPropertyValues("mall.installment.product-id=202").run(context -> {
            MallInstallmentProperties properties = context.getBean(MallInstallmentProperties.class);
            assertThat(properties.getProductId()).isEqualTo(202L);
        });
    }

    @Test
    void missingProductIdDoesNotUseZeroDefault() {
        contextRunner.run(context -> {
            MallInstallmentProperties properties = context.getBean(MallInstallmentProperties.class);
            assertThat(properties.getProductId()).isNull();
        });
    }
}
