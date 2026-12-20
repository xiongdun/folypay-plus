package com.folypay.mall.integration.foal;

import com.folypay.mall.integration.foal.config.FoalConfigurationValidator;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FoalIntegrationPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class))
        .withUserConfiguration(FoalIntegrationProperties.class);

    @Test
    void disabledByDefaultAndBindsTypedTimeoutsAndPaths() {
        contextRunner.run(context -> assertThat(context.getBean(FoalIntegrationProperties.class).isEnabled()).isFalse());
        contextRunner.withPropertyValues(
            "mall.integration.foal.connect-timeout=3s",
            "mall.integration.foal.read-timeout=7s",
            "mall.integration.foal.paths.create-order=/synthetic/create",
            "mall.integration.foal.sync.page-size=42"
        ).run(context -> {
            FoalIntegrationProperties properties = context.getBean(FoalIntegrationProperties.class);
            assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofSeconds(3));
            assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofSeconds(7));
            assertThat(properties.getPaths().getCreateOrder()).isEqualTo("/synthetic/create");
            assertThat(properties.getSync().getPageSize()).isEqualTo(42);
        });
    }

    @Test
    void validGroupCanCloseNewOrdersWithoutBreakingInflightRecovery() {
        FoalIntegrationProperties properties = FoalTestSupport.properties();
        properties.setNewOrdersEnabled(false);
        assertThatCode(() -> new FoalConfigurationValidator(properties).validate()).doesNotThrowAnyException();
        properties.setConfigVersion("offline-release-rollback");
        assertThatCode(() -> new FoalConfigurationValidator(properties).validate()).doesNotThrowAnyException();
    }

    @Test
    void enabledRejectsMissingCredentialsPathsAndTimeoutWithoutLeakingValues() {
        FoalIntegrationProperties properties = FoalTestSupport.properties();
        properties.setClientSecret("do-not-leak-secret");
        properties.getPaths().setCreateOrder("");
        assertThatThrownBy(() -> new FoalConfigurationValidator(properties).validate())
            .hasMessageContaining("paths.create-order")
            .hasMessageNotContaining("do-not-leak-secret");
        properties.getPaths().setCreateOrder("/v1/foal/order/create");
        properties.setClientSecret("");
        assertThatThrownBy(() -> new FoalConfigurationValidator(properties).validate())
            .hasMessageContaining("client-secret")
            .hasMessageNotContaining("do-not-leak-secret");
        properties.setClientSecret("secret-test");
        properties.setReadTimeout(Duration.ZERO);
        assertThatThrownBy(() -> new FoalConfigurationValidator(properties).validate())
            .hasMessageContaining("read-timeout");
    }

    @Test
    void legacyDefaultAddressAndUnsafeProductionUrlAreRejected() {
        FoalIntegrationProperties properties = FoalTestSupport.properties();
        properties.setBaseUrl("https://test-open-api.foalcar.com");
        assertThatThrownBy(() -> new FoalConfigurationValidator(properties).validate())
            .hasMessageContaining("不得复用旧默认地址");
        properties.setBaseUrl("http://foal.production.example");
        properties.setEnvironment("production");
        assertThatThrownBy(() -> new FoalConfigurationValidator(properties).validate())
            .hasMessageContaining("HTTPS");
    }

    @Test
    void prodAndProductionRejectMockEvenWhenChannelDisabled() {
        for (String environment : new String[]{"prod", "production", "PROD"}) {
            FoalIntegrationProperties properties = FoalTestSupport.properties();
            properties.setEnabled(false);
            properties.setNewOrdersEnabled(false);
            properties.setEnvironment(environment);
            properties.setCreateOrderMock(true);
            assertThatThrownBy(() -> new FoalConfigurationValidator(properties).validate())
                .hasMessageContaining("生产环境禁止 Mock");
        }
    }

    @Test
    void rollbackCannotEnableNewOrdersWhileWholeChannelIsDisabled() {
        FoalIntegrationProperties properties = FoalTestSupport.properties();
        properties.setEnabled(false);
        properties.setNewOrdersEnabled(true);
        assertThatThrownBy(() -> new FoalConfigurationValidator(properties).validate())
            .hasMessageContaining("new-orders-enabled");
    }

    @Test
    void productionCannotDisableCallbackHttpsRequirement() {
        FoalIntegrationProperties properties = FoalTestSupport.properties();
        properties.setEnvironment("production");
        properties.setBaseUrl("https://foal.production.example");
        properties.getCallback().setRequireHttps(false);
        assertThatThrownBy(() -> new FoalConfigurationValidator(properties).validate())
            .hasMessageContaining("callback.require-https");
    }
}
