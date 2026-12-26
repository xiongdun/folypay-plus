package com.folypay.common.core.constant;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 菜单权限标识校验需要覆盖项目已有的连字符和多级业务段。 */
class PermissionRegexTest {

    @Test
    void acceptsStandardHyphenatedAndMultiLevelPermissions() {
        for (String permission : new String[]{"", "tool:build:list", "credit:product-risk:list",
            "credit:payment:order:retry-posting", "credit:grant:line:adjust:request", "risk:alert:*"}) {
            assertTrue(permission.matches(RegexConstants.PERMISSION_STRING), permission);
        }
    }

    @Test
    void rejectsMissingSegmentsEmptySegmentsAndUnsupportedCharacters() {
        for (String permission : new String[]{"credit_product_risk", "credit:product-risk", "*:product-risk:list",
            "credit::list", "credit:product risk:list", "credit:product-risk:list!", "credit:product-risk:list:"}) {
            assertFalse(permission.matches(RegexConstants.PERMISSION_STRING), permission);
        }
    }
}
