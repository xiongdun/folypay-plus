package com.folypay.risk.controller;

import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.encrypt.config.ApiDecryptAutoConfiguration;
import com.folypay.common.encrypt.config.EncryptorAutoConfiguration;
import com.folypay.common.encrypt.core.EncryptContextFactory;
import com.folypay.common.encrypt.core.EncryptedFieldProcessor;
import com.folypay.common.encrypt.core.EncryptorManager;
import com.folypay.common.encrypt.enums.AlgorithmType;
import com.folypay.common.encrypt.enums.EncodeType;
import com.folypay.common.encrypt.properties.EncryptorProperties;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.domain.RiskListEntry;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** 字段加密、接口加密条件开关和脱敏权限的离线测试。 */
class RiskEncryptionContractTest {

    @Test
    void sensitiveEntityFieldsUseExistingEncryptorAndMaskingPermissions() throws Exception {
        assertEncryptField(RiskListEntry.class.getDeclaredField("subjectValue"));
        assertEncryptField(RiskAlert.class.getDeclaredField("evidenceData"));
        assertEncryptField(RiskDecisionPayload.class.getDeclaredField("payloadSummary"));
        assertEncryptField(RiskDecisionFeature.class.getDeclaredField("valueString"));
        assertEncryptField(RiskDecisionModel.class.getDeclaredField("inputSummary"));
        Sensitive sensitive = RiskListEntryVo.class.getDeclaredField("subjectValue").getAnnotation(Sensitive.class);
        assertNotNull(sensitive);
        assertEquals(List.of("risk:list:sensitive"), List.of(sensitive.perms()));
        assertEquals("1380****000", SensitiveStrategy.STRING_MASK.desensitizer().apply("13800138000"));
    }

    @Test
    void fieldEncryptionSwitchRoundTripsOnlyWhenEnabled() {
        RiskListEntry disabled = new RiskListEntry();
        disabled.setSubjectValue("13800138000");
        assertEquals("13800138000", disabled.getSubjectValue());

        EncryptorProperties properties = new EncryptorProperties();
        properties.setAlgorithm(AlgorithmType.AES);
        properties.setEncode(EncodeType.BASE64);
        properties.setPassword("1234567890abcdef");
        EncryptedFieldProcessor processor = new EncryptedFieldProcessor(new EncryptorManager(""),
            new EncryptContextFactory(properties));
        RiskListEntry enabled = new RiskListEntry();
        enabled.setSubjectValue("13800138000");
        List<EncryptedFieldProcessor.FieldSnapshot> snapshots = processor.encrypt(enabled);
        try {
            assertNotEquals("13800138000", enabled.getSubjectValue());
            processor.decrypt(enabled);
            assertEquals("13800138000", enabled.getSubjectValue());
        } finally {
            snapshots.forEach(EncryptedFieldProcessor.FieldSnapshot::restore);
        }
    }

    @Test
    void mybatisEncryptorAutoConfigurationHonorsSwitch() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(EncryptorAutoConfiguration.class));
        runner.withPropertyValues("mybatis-encryptor.enable=false")
            .run(context -> assertFalse(context.containsBean("encryptorManager")));
        runner.withPropertyValues("mybatis-encryptor.enable=true", "mybatis-encryptor.algorithm=AES",
                "mybatis-encryptor.password=1234567890abcdef")
            .run(context -> assertTrue(context.containsBean("encryptorManager")));
    }

    @Test
    void apiEncryptionAutoConfigurationHonorsSwitchAndRequiresKeys() {
        Map<String, String> keys = EncryptUtils.generateRsaKey();
        ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ApiDecryptAutoConfiguration.class))
            .withBean(RequestMappingHandlerMapping.class, () -> mock(RequestMappingHandlerMapping.class))
            .withBean(HandlerExceptionResolver.class, () -> mock(HandlerExceptionResolver.class));
        runner.withPropertyValues("api-decrypt.enabled=false")
            .run(context -> assertFalse(context.containsBean("cryptoFilter")));
        runner.withPropertyValues("api-decrypt.enabled=true", "api-decrypt.headerFlag=encrypt-key",
                "api-decrypt.publicKey=" + keys.get(EncryptUtils.PUBLIC_KEY),
                "api-decrypt.privateKey=" + keys.get(EncryptUtils.PRIVATE_KEY))
            .run(context -> assertTrue(context.containsBean("cryptoFilter")));
    }

    private void assertEncryptField(Field field) {
        assertNotNull(field.getAnnotation(EncryptField.class), field.getDeclaringClass().getSimpleName()
            + "." + field.getName() + "缺少字段加密");
    }
}
