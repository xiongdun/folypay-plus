package com.folypay.credit.core.impl;

import com.folypay.credit.core.RiskService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 风控客户端模式条件配置测试。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
class RiskClientModeConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withUserConfiguration(MockRiskServiceImpl.class, DubboRiskServiceImpl.class);

    @Test
    void testDefaultModeOnlyCreatesDubboService() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(RiskService.class);
            assertThat(context).hasSingleBean(DubboRiskServiceImpl.class);
            assertThat(context).doesNotHaveBean(MockRiskServiceImpl.class);
        });
    }

    @Test
    void testMockModeOnlyCreatesMockService() {
        contextRunner.withPropertyValues("risk.client.mode=mock").run(context -> {
            assertThat(context).hasSingleBean(RiskService.class);
            assertThat(context).hasSingleBean(MockRiskServiceImpl.class);
            assertThat(context).doesNotHaveBean(DubboRiskServiceImpl.class);
        });
    }

    @Test
    void testDubboModeOnlyCreatesDubboService() {
        contextRunner.withPropertyValues("risk.client.mode=dubbo").run(context -> {
            assertThat(context).hasSingleBean(RiskService.class);
            assertThat(context).hasSingleBean(DubboRiskServiceImpl.class);
            assertThat(context).doesNotHaveBean(MockRiskServiceImpl.class);
        });
    }

    @Test
    void testUnknownModeDoesNotEnableMockPass() {
        contextRunner.withPropertyValues("risk.client.mode=unknown").run(context ->
            assertThat(context).doesNotHaveBean(RiskService.class));
    }

    @Test
    void testMockModeIsAllowedForDevAndTestProfiles() {
        for (String profile : new String[]{"dev", "test"}) {
            contextRunner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues("risk.client.mode=mock").run(context -> {
                    assertThat(context).hasSingleBean(MockRiskServiceImpl.class);
                    assertThat(context).doesNotHaveBean(DubboRiskServiceImpl.class);
                });
        }
    }

    @Test
    void testProductionProfilesRejectMock() {
        for (String profile : new String[]{"prod", "production"}) {
            contextRunner.withInitializer(context -> context.getEnvironment().setActiveProfiles(profile))
                .withPropertyValues("risk.client.mode=mock").run(context ->
                    assertThat(context).doesNotHaveBean(RiskService.class));
        }
    }

}
