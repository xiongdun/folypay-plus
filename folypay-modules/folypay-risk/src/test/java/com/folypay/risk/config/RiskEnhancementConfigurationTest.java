package com.folypay.risk.config;

import com.folypay.risk.config.properties.RiskBlacklistProperties;
import com.folypay.risk.config.properties.RiskExternalDataProperties;
import com.folypay.risk.config.properties.RiskFraudProperties;
import com.folypay.risk.config.properties.RiskModelServiceProperties;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 风控新增能力配置绑定、缺失拒绝与生产禁用 Mock 测试。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
class RiskEnhancementConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class))
        .withUserConfiguration(RiskExternalDataProperties.class, RiskModelServiceProperties.class,
            RiskFraudProperties.class, RiskBlacklistProperties.class, RiskPostloanProperties.class,
            RiskEnhancementConfigurationValidator.class);

    @Test
    void defaultConfigurationIsOffAndValid() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(RiskExternalDataProperties.class).isEnabled()).isFalse();
            assertThat(context.getBean(RiskModelServiceProperties.class).isEnabled()).isFalse();
            assertThat(context.getBean(RiskFraudProperties.class).isEnabled()).isFalse();
            assertThat(context.getBean(RiskBlacklistProperties.class).isEnabled()).isFalse();
            assertThat(context.getBean(RiskPostloanProperties.class).isEnabled()).isFalse();
        });
    }

    @Test
    void explicitConfigurationBindsAndPassesValidation() {
        runner.withPropertyValues(
                "risk.external-data.enabled=true",
                "risk.external-data.degrade-path=WAITING_DATA",
                "risk.external-data.providers.buro.enabled=true",
                "risk.external-data.providers.buro.purpose=CREDIT_ASSESSMENT",
                "risk.external-data.providers.buro.base-url=https://buro.example.test",
                "risk.external-data.providers.buro.api-key=env-api-key",
                "risk.external-data.providers.buro.api-secret=env-api-secret",
                "risk.external-data.providers.buro.cache-ttl=PT12H",
                "risk.external-data.providers.buro.daily-quota=100",
                "risk.model-service.enabled=true",
                "risk.model-service.provider=ml-gateway",
                "risk.model-service.base-url=https://model.example.test",
                "risk.model-service.token=env-token",
                "risk.model-service.pmml-enabled=true",
                "risk.model-service.degrade-path=MANUAL",
                "risk.fraud.enabled=true",
                "risk.fraud.device-fingerprint-enabled=true",
                "risk.fraud.behavior-event-enabled=true",
                "risk.fraud.relation-graph-enabled=true",
                "risk.fraud.relation-max-depth=2",
                "risk.fraud.relation-max-nodes=30",
                "risk.blacklist.enabled=true",
                "risk.blacklist.evidence-enabled=true",
                "risk.blacklist.import-enabled=true",
                "risk.blacklist.scoring-enabled=true",
                "risk.blacklist.scoring-version=v1",
                "risk.postloan.enabled=true",
                "risk.postloan.configurable-strategy-enabled=true",
                "risk.postloan.auto-dispatch-enabled=true",
                "risk.postloan.dispatch-backoff=PT5M")
            .run(context -> {
                assertThat(context).hasNotFailed();
                RiskExternalDataProperties.Provider buro = context.getBean(RiskExternalDataProperties.class)
                    .getProviders().get("buro");
                assertThat(buro.getPurpose()).isEqualTo("CREDIT_ASSESSMENT");
                assertThat(buro.getCacheTtl()).isEqualTo(Duration.ofHours(12));
                assertThat(buro.getDailyQuota()).isEqualTo(100L);
                assertThat(context.getBean(RiskModelServiceProperties.class).getToken()).isEqualTo("env-token");
                assertThat(context.getBean(RiskFraudProperties.class).getRelationMaxNodes()).isEqualTo(30);
                assertThat(context.getBean(RiskBlacklistProperties.class).getScoringVersion()).isEqualTo("v1");
                assertThat(context.getBean(RiskPostloanProperties.class).getDispatchBackoff())
                    .isEqualTo(Duration.ofMinutes(5));
            });
    }

    @Test
    void enabledExternalProviderWithoutCredentialIsRejected() {
        runner.withPropertyValues(
                "risk.external-data.enabled=true",
                "risk.external-data.providers.buro.enabled=true",
                "risk.external-data.providers.buro.purpose=CREDIT_ASSESSMENT",
                "risk.external-data.providers.buro.base-url=https://buro.example.test")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("api-key is required");
            });
    }

    @Test
    void enabledModelServiceWithoutTokenIsRejected() {
        runner.withPropertyValues(
                "risk.model-service.enabled=true",
                "risk.model-service.provider=ml-gateway",
                "risk.model-service.base-url=https://model.example.test")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("risk.model-service.token");
            });
    }

    @Test
    void blacklistScoringWithoutVersionIsRejected() {
        runner.withPropertyValues(
                "risk.blacklist.enabled=true",
                "risk.blacklist.scoring-enabled=true")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("scoring-version is required");
            });
    }

    @Test
    void childCapabilityWithoutMasterSwitchIsRejected() {
        runner.withPropertyValues("risk.fraud.device-fingerprint-enabled=true")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("risk.fraud.enabled is required");
            });
        runner.withPropertyValues(
                "risk.postloan.enabled=true",
                "risk.postloan.configurable-strategy-enabled=true",
                "risk.postloan.auto-dispatch-enabled=true",
                "risk.postloan.high-impact-approval-required=false")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining("high-impact-approval-required");
            });
    }

    @Test
    void productionRejectsEveryMockSwitch() {
        String[] mockProperties = {
            "risk.external-data.enabled=true",
            "risk.external-data.providers.buro.enabled=true",
            "risk.external-data.providers.buro.purpose=CREDIT_ASSESSMENT",
            "risk.external-data.providers.buro.base-url=https://buro.example.test",
            "risk.external-data.providers.buro.api-key=env-api-key",
            "risk.external-data.providers.buro.mock-enabled=true"
        };
        for (String profile : new String[]{"prod", "production"}) {
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues(mockProperties)
                .run(context -> assertMockRejected(context));
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues("risk.model-service.mock-enabled=true")
                .run(context -> assertMockRejected(context));
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues("risk.fraud.mock-enabled=true")
                .run(context -> assertMockRejected(context));
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues("risk.blacklist.mock-enabled=true")
                .run(context -> assertMockRejected(context));
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues("risk.postloan.mock-enabled=true")
                .run(context -> assertMockRejected(context));
        }
    }

    @Test
    void nonProductionAllowsExplicitMockSwitch() {
        runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("test"))
            .withPropertyValues("risk.fraud.enabled=true", "risk.fraud.mock-enabled=true")
            .run(context -> assertThat(context).hasNotFailed());
    }

    private static void assertMockRejected(org.springframework.boot.test.context.assertj.AssertableApplicationContext context) {
        assertThat(context).hasFailed();
        assertThat(context.getStartupFailure()).hasMessageContaining("mock-enabled is forbidden in production");
    }
}
