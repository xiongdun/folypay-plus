package com.folypay.credit;

import com.folypay.credit.config.properties.CreditBehaviorProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 行为数据配置读取单元测试(采集开关默认关闭/授权类型对应/最低同意方式)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
class CreditBehaviorPropertiesTest {

    @Test
    void testCollectSwitchDefaultOff() {
        CreditBehaviorProperties properties = new CreditBehaviorProperties();
        // 未配置时一律关闭
        assertFalse(properties.isCollectEnabled("CONTACT_BOOK"));
        assertFalse(properties.isCollectEnabled(null));
        properties.getCollectSwitches().put("INSTALLED_APPS", true);
        properties.getCollectSwitches().put("CALL_LOG", false);
        assertTrue(properties.isCollectEnabled("INSTALLED_APPS"));
        assertFalse(properties.isCollectEnabled("CALL_LOG"));
    }

    @Test
    void testConsentTypeAndRequiredMethod() {
        CreditBehaviorProperties properties = new CreditBehaviorProperties();
        assertNull(properties.consentTypeFor("CONTACT_BOOK"));
        assertEquals(CreditBehaviorProperties.DEFAULT_REQUIRED_METHOD, properties.requiredMethodFor("ANY_TYPE"));
        properties.getConsentTypes().put("CONTACT_BOOK", "CONTACT_BOOK");
        properties.getConsentMethods().put("CONTACT_BOOK", "EXPRESS_WRITTEN");
        assertEquals("CONTACT_BOOK", properties.consentTypeFor("CONTACT_BOOK"));
        assertEquals("EXPRESS_WRITTEN", properties.requiredMethodFor("CONTACT_BOOK"));
    }

    @Test
    void testBehaviorConfigurationBindsConsentAndSecretsWithoutDefaults() {
        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class))
            .withUserConfiguration(CreditBehaviorProperties.class)
            .withPropertyValues(
                "credit.behavior.collect-switches[CONTACT_BOOK]=true",
                "credit.behavior.consent-types[CONTACT_BOOK]=CONTACT_BOOK",
                "credit.behavior.consent-methods[CONTACT_BOOK]=EXPRESS_WRITTEN",
                "credit.behavior.file-encrypt-key=1234567890123456",
                "credit.behavior.hash-key=test-hash-key",
                "credit.behavior.hash-key-version=v2")
            .run(context -> {
                CreditBehaviorProperties properties = context.getBean(CreditBehaviorProperties.class);
                assertTrue(properties.isCollectEnabled("CONTACT_BOOK"), properties.getCollectSwitches().toString());
                assertFalse(properties.isCollectEnabled("CALL_LOG"));
                assertEquals("CONTACT_BOOK", properties.consentTypeFor("CONTACT_BOOK"));
                assertEquals("EXPRESS_WRITTEN", properties.requiredMethodFor("CONTACT_BOOK"));
                assertEquals("1234567890123456", properties.getFileEncryptKey());
                assertEquals("test-hash-key", properties.getHashKey());
                assertEquals("v2", properties.getHashKeyVersion());
            });
    }

}
