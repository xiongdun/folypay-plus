package com.folypay.credit.config;

import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.config.properties.CreditCollectionProperties;
import com.folypay.credit.config.properties.CreditDeviceProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 进件采集与催收分案配置绑定、缺失拒绝与生产禁用 Mock 测试。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
class CreditEnhancementConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class))
        .withUserConfiguration(CreditBehaviorProperties.class, CreditDeviceProperties.class,
            CreditCollectionProperties.class, CreditEnhancementConfigurationValidator.class);

    @Test
    void defaultConfigurationIsOffAndValid() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            CreditBehaviorProperties behavior = context.getBean(CreditBehaviorProperties.class);
            assertThat(behavior.isEventEnabled()).isFalse();
            assertThat(behavior.isEventAllowed(anyEventType())).isFalse();
            assertThat(context.getBean(CreditDeviceProperties.class).isEnabled()).isFalse();
            assertThat(context.getBean(CreditCollectionProperties.class).isEnabled()).isFalse();
        });
    }

    @Test
    void explicitConfigurationBindsAndPassesValidation() {
        runner.withPropertyValues(
                "credit.behavior.event-enabled=true",
                "credit.behavior.event-allowed-types[0]=APP_OPEN",
                "credit.behavior.event-allowed-types[1]=FORM_STEP",
                "credit.behavior.event-batch-size=100",
                "credit.behavior.event-retention-days=90",
                "credit.behavior.hash-key=env-hash-key",
                "credit.device.enabled=true",
                "credit.device.provider=SDK",
                "credit.device.hash-key=env-device-hash-key",
                "credit.device.hash-key-version=v1",
                "credit.device.required-sdk-version=1.2.0",
                "credit.collection.enabled=true",
                "credit.collection.configurable-strategy-enabled=true",
                "credit.collection.assignment-enabled=true",
                "credit.collection.max-cases-per-collector=150",
                "credit.collection.contact-window-start=9",
                "credit.collection.contact-window-end=19")
            .run(context -> {
                assertThat(context).hasNotFailed();
                CreditBehaviorProperties behavior = context.getBean(CreditBehaviorProperties.class);
                assertThat(behavior.getEventAllowedTypes()).containsExactly("APP_OPEN", "FORM_STEP");
                assertThat(behavior.isEventAllowed("APP_OPEN")).isTrue();
                assertThat(behavior.isEventAllowed("CALL_LOG")).isFalse();
                assertThat(context.getBean(CreditDeviceProperties.class).getRequiredSdkVersion()).isEqualTo("1.2.0");
                assertThat(context.getBean(CreditCollectionProperties.class).getMaxCasesPerCollector()).isEqualTo(150);
            });
    }

    @Test
    void behaviorEventWithoutHashKeyOrAllowedTypesIsRejected() {
        runner.withPropertyValues("credit.behavior.event-enabled=true",
                "credit.behavior.event-allowed-types[0]=APP_OPEN")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("credit.behavior.hash-key is required");
            });
        runner.withPropertyValues("credit.behavior.event-enabled=true", "credit.behavior.hash-key=env-hash-key")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("event-allowed-types");
            });
    }

    @Test
    void deviceProviderWithoutCredentialsIsRejected() {
        runner.withPropertyValues(
                "credit.device.enabled=true",
                "credit.device.provider=vendor",
                "credit.device.base-url=https://device.example.test",
                "credit.device.hash-key=env-device-hash-key",
                "credit.device.hash-key-version=v1")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("credit.device.api-key is required");
            });
    }

    @Test
    void collectionOutsourcingWithoutApprovalIsRejected() {
        runner.withPropertyValues(
                "credit.collection.enabled=true",
                "credit.collection.outsourcing-enabled=true")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("outsourcing approval is required");
            });
    }

    @Test
    void subCapabilityWithoutMasterSwitchIsRejected() {
        runner.withPropertyValues("credit.collection.assignment-enabled=true")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("credit.collection.enabled is required");
            });
        runner.withPropertyValues("credit.behavior.event-allowed-types[0]=APP_OPEN")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("credit.behavior.event-enabled is required");
            });
    }

    @Test
    void productionRejectsMockSwitches() {
        for (String profile : new String[]{"prod", "production"}) {
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues("credit.device.mock-enabled=true")
                .run(CreditEnhancementConfigurationTest::assertMockRejected);
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues("credit.collection.mock-enabled=true")
                .run(CreditEnhancementConfigurationTest::assertMockRejected);
        }
    }

    @Test
    void nonProductionAllowsExplicitMockSwitch() {
        runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("test"))
            .withPropertyValues("credit.collection.enabled=true", "credit.collection.mock-enabled=true")
            .run(context -> assertThat(context).hasNotFailed());
    }

    private static String anyEventType() {
        return "APP_OPEN";
    }

    private static void assertMockRejected(AssertableApplicationContext context) {
        assertThat(context).hasFailed();
        assertThat(context.getStartupFailure()).hasMessageContaining("mock-enabled is forbidden in production");
    }
}
