package com.folypay.resource.config;

import com.folypay.common.mail.config.properties.MailProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 资源服务外部供应商配置结构与环境化回归。
 */
class ResourceIntegrationConfigTest {

    private static final Pattern PROPERTY = Pattern.compile("(?m)^\\s*([a-z][a-z0-9-]*):\\s*(\\S+)\\s*$");

    @Test
    void sensitiveMailAndSmsSettingsUseEnvironmentVariables() throws Exception {
        String yaml = readProjectFile("script/config/nacos/folypay-resource.yml");
        Map<String, String> expected = Map.ofEntries(
            Map.entry("host", "MAIL_HOST"),
            Map.entry("from", "MAIL_FROM"),
            Map.entry("user", "MAIL_USER"),
            Map.entry("pass", "MAIL_PASS"),
            Map.entry("access-key-id", "SMS_CONFIG1_ACCESS_KEY_ID"),
            Map.entry("access-key-secret", "SMS_CONFIG1_ACCESS_KEY_SECRET"),
            Map.entry("signature", "SMS_CONFIG1_SIGNATURE"),
            Map.entry("sdk-app-id", "SMS_CONFIG1_SDK_APP_ID")
        );

        Matcher matcher = PROPERTY.matcher(yaml);
        while (matcher.find()) {
            String key = matcher.group(1);
            if ("host".equals(key) || "from".equals(key) || "user".equals(key) || "pass".equals(key)) {
                assertTrue(isExternalized(matcher.group(2), expected.get(key)), "邮件配置未环境化: " + key);
            }
        }

        assertExternalizedProperty(yaml, "config1", "access-key-id", "SMS_CONFIG1_ACCESS_KEY_ID");
        assertExternalizedProperty(yaml, "config1", "access-key-secret", "SMS_CONFIG1_ACCESS_KEY_SECRET");
        assertExternalizedProperty(yaml, "config1", "signature", "SMS_CONFIG1_SIGNATURE");
        assertExternalizedProperty(yaml, "config1", "sdk-app-id", "SMS_CONFIG1_SDK_APP_ID");
        assertExternalizedProperty(yaml, "config2", "access-key-id", "SMS_CONFIG2_ACCESS_KEY_ID");
        assertExternalizedProperty(yaml, "config2", "access-key-secret", "SMS_CONFIG2_ACCESS_KEY_SECRET");
        assertExternalizedProperty(yaml, "config2", "signature", "SMS_CONFIG2_SIGNATURE");
        assertExternalizedProperty(yaml, "config2", "sdk-app-id", "SMS_CONFIG2_SDK_APP_ID");

        assertFalse(isExternalized("literal-secret", "MAIL_PASS"), "字面密钥不应通过校验");
        assertFalse(isExternalized("${MAIL_PASS:literal-secret}", "MAIL_PASS"), "密钥不应携带默认值");
    }

    @Test
    void existingMailAndSmsStructureIsPreserved() throws Exception {
        String yaml = readProjectFile("script/config/nacos/folypay-resource.yml");
        assertTrue(yaml.contains("mail:"));
        assertTrue(yaml.contains("sms:"));
        assertTrue(yaml.contains("blends:"));
        assertTrue(yaml.contains("config1:"));
        assertTrue(yaml.contains("config2:"));
        assertTrue(yaml.contains("config-type: yaml"));
        assertTrue(yaml.contains("restricted: true"));
        assertTrue(yaml.contains("minute-max: 1"));
        assertTrue(yaml.contains("account-max: 30"));
        assertTrue(yaml.contains("starttlsEnable: ${MAIL_STARTTLS_ENABLE:true}"));
        assertTrue(yaml.contains("sslEnable: ${MAIL_SSL_ENABLE:true}"));
    }

    @Test
    void mailPropertiesBindWithoutLeakingSecretInConfigurationFailure() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class))
            .withUserConfiguration(MailProperties.class);

        runner.withPropertyValues(
            "mail.host=smtp.example.com",
            "mail.port=465",
            "mail.from=sender@example.com",
            "mail.user=sender@example.com",
            "mail.pass=synthetic-secret"
        ).run(context -> {
            MailProperties properties = context.getBean(MailProperties.class);
            assertEquals("smtp.example.com", properties.getHost());
            assertEquals(465, properties.getPort());
            assertEquals("synthetic-secret", properties.getPass());
        });

        runner.withPropertyValues("mail.port=invalid", "mail.pass=synthetic-secret").run(context -> {
            Throwable failure = context.getStartupFailure();
            assertNotNull(failure, "非法端口应导致配置绑定失败");
            StringBuilder messages = new StringBuilder();
            Throwable current = failure;
            while (current != null) {
                messages.append(current.getClass().getName()).append(':').append(current.getMessage());
                current = current.getCause();
            }
            assertFalse(messages.toString().contains("synthetic-secret"), "配置异常不得包含敏感值");
        });
    }

    @Test
    void resourceProvidersKeepRemoteContractsAndDoNotLogCredentials() throws Exception {
        String sms = readProjectFile(
            "folypay-modules/folypay-resource/src/main/java/com/folypay/resource/dubbo/RemoteSmsServiceImpl.java");
        String mail = readProjectFile(
            "folypay-modules/folypay-resource/src/main/java/com/folypay/resource/dubbo/RemoteMailServiceImpl.java");
        String file = readProjectFile(
            "folypay-modules/folypay-resource/src/main/java/com/folypay/resource/dubbo/RemoteFileServiceImpl.java");
        assertTrue(sms.contains("implements RemoteSmsService"));
        assertTrue(mail.contains("implements RemoteMailService"));
        assertTrue(file.contains("implements RemoteFileService"));

        String translation = readProjectFile(
            "folypay-common/folypay-common-translation/src/main/java/com/folypay/common/translation/core/impl/OssUrlTranslationImpl.java");
        assertTrue(translation.contains("RemoteFileService"));

        for (String source : new String[]{sms, mail, file, translation}) {
            assertFalse(source.contains("getPass()"));
            assertFalse(source.contains("getSecretKey()"));
            assertFalse(source.contains("getAccessKey()"));
        }
    }

    @Test
    void installmentUploadUsesExternalizedEncryptionAndControlledCustomerEndpoint() throws Exception {
        String yaml = readProjectFile("script/config/nacos/folypay-resource.yml");
        assertTrue(yaml.contains("encryption-key: ${RESOURCE_INSTALLMENT_FILE_ENCRYPT_KEY:}"));
        assertTrue(yaml.contains("encryption-key: ${RESOURCE_STORE_FILE_ENCRYPT_KEY:}"));
        assertFalse(yaml.contains("RESOURCE_INSTALLMENT_FILE_ENCRYPT_KEY:change"));

        String compose = readProjectFile("script/docker/docker-compose.yml");
        String release = readProjectFile("script/docker/release.sh");
        for (String key : new String[]{"RESOURCE_INSTALLMENT_FILE_ENCRYPT_KEY", "RESOURCE_STORE_FILE_ENCRYPT_KEY"}) {
            assertTrue(compose.contains(key + ": ${" + key + ":-}"), "compose 未透传: " + key);
            assertTrue(release.contains(key), "release.sh 未透传: " + key);
        }

        String controller = readProjectFile(
            "folypay-modules/folypay-resource/src/main/java/com/folypay/resource/controller/AppInstallmentFileController.java");
        String service = readProjectFile(
            "folypay-modules/folypay-resource/src/main/java/com/folypay/resource/service/AppInstallmentFileService.java");
        assertTrue(controller.contains("@SaCheckLogin"));
        assertTrue(controller.contains("LoginHelper.getUserId()"));
        assertFalse(controller.contains("@SaCheckPermission(\"system:oss:upload\")"));
        assertFalse(controller.contains("@RequestParam Long customerId"));
        assertFalse(service.contains("log.info"));
        assertFalse(service.contains("log.debug"));
    }

    private void assertExternalizedProperty(String yaml, String section, String key, String environmentVariable) {
        int sectionStart = yaml.indexOf("    " + section + ":");
        assertTrue(sectionStart >= 0, "缺少配置段: " + section);
        int nextSection = yaml.indexOf("\n    config", sectionStart + 1);
        String body = yaml.substring(sectionStart, nextSection >= 0 ? nextSection : yaml.length());
        Matcher matcher = Pattern.compile("(?m)^\\s*" + Pattern.quote(key) + ":\\s*(\\S+)\\s*$").matcher(body);
        assertTrue(matcher.find(), "缺少配置: " + section + "." + key);
        assertTrue(isExternalized(matcher.group(1), environmentVariable), "配置未环境化: " + section + "." + key);
    }

    private boolean isExternalized(String value, String environmentVariable) {
        return ("${" + environmentVariable + ":}").equals(value);
    }

    private String readProjectFile(String relativePath) throws Exception {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (current != null) {
            Path candidate = current.resolve(relativePath);
            if (Files.exists(candidate)) {
                return Files.readString(candidate);
            }
            current = current.getParent();
        }
        assertNotNull(null, "未找到项目文件: " + relativePath);
        return "";
    }
}
