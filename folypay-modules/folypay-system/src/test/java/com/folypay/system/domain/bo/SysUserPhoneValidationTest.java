package com.folypay.system.domain.bo;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SysUserPhoneValidationTest {

    private ValidatorFactory factory;
    private Validator validator;

    @BeforeEach
    void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterEach
    void tearDown() {
        factory.close();
    }

    @Test
    void adminUserAndProfileAcceptMexicanInternationalAndChinaPhones() {
        for (String phone : new String[]{"5121233333", "+52 512 123 3333", "525121233333", "15888888888", "+86 138 0013 8000"}) {
            SysUserBo user = new SysUserBo();
            user.setUserName("customer");
            user.setNickName("Customer");
            user.setRoleIds(new Long[]{2L});
            user.setPhoneNumber(phone);
            assertTrue(validator.validate(user).isEmpty(), phone);

            SysUserProfileBo profile = new SysUserProfileBo();
            profile.setNickName("Customer");
            profile.setPhoneNumber(phone);
            assertTrue(validator.validate(profile).isEmpty(), phone);
        }
    }

    @Test
    void adminUserAndProfileRejectInvalidOrOverlongPhones() {
        SysUserBo invalidUser = new SysUserBo();
        invalidUser.setUserName("customer");
        invalidUser.setNickName("Customer");
        invalidUser.setRoleIds(new Long[]{2L});
        invalidUser.setPhoneNumber("abc");
        assertFalse(validator.validate(invalidUser).isEmpty());

        SysUserProfileBo overlong = new SysUserProfileBo();
        overlong.setPhoneNumber("+52 512 123 3333 5555555555");
        assertFalse(validator.validate(overlong).isEmpty());
    }
}
