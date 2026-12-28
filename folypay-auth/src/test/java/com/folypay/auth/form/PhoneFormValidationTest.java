package com.folypay.auth.form;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhoneFormValidationTest {

    private jakarta.validation.ValidatorFactory factory;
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
    void smsLoginAcceptsMexicanAndInternationalPhonesAndRejectsInvalidInput() {
        for (String phone : new String[]{"+525121233333", "5121233333", "+52 512 123 3333", "15888888888", "+86 138 0013 8000"}) {
            SmsLoginBody body = new SmsLoginBody();
            body.setClientId("client");
            body.setGrantType("sms");
            body.setPhoneNumber(phone);
            body.setSmsCode("1234");
            assertTrue(validator.validate(body).isEmpty(), phone);
        }
        assertFalse(validator.validate(smsBody("abc")).isEmpty());
        assertFalse(validator.validate(smsBody("12345")).isEmpty());
        assertFalse(validator.validate(smsBody("++525121233333")).isEmpty());
    }

    @Test
    void registerAndBindAcceptPhoneNumbersWithoutUsernameOrUserId() {
        for (String phone : new String[]{"5121233333", "+52 512 123 3333", "15888888888"}) {
            RegisterBody register = new RegisterBody();
            register.setClientId("client");
            register.setGrantType("password");
            register.setPhoneNumber(phone);
            register.setSmsCode("1234");
            register.setPassword("secret123");
            register.setUserType("app_user");
            Set<ConstraintViolation<RegisterBody>> violations = validator.validate(register);
            assertTrue(violations.isEmpty(), phone + " " + violations);

            PhoneBindBody bind = new PhoneBindBody();
            bind.setPhoneNumber(phone);
            bind.setSmsCode("1234");
            assertTrue(validator.validate(bind).isEmpty(), phone);
        }

        RegisterBody missingSms = new RegisterBody();
        missingSms.setPhoneNumber("5121233333");
        missingSms.setPassword("secret123");
        assertFalse(validator.validate(missingSms).isEmpty());

        PhoneBindBody invalidBind = new PhoneBindBody();
        invalidBind.setPhoneNumber("not-a-phone");
        invalidBind.setSmsCode("1234");
        assertFalse(validator.validate(invalidBind).isEmpty());
    }

    private SmsLoginBody smsBody(String phone) {
        SmsLoginBody body = new SmsLoginBody();
        body.setClientId("client");
        body.setGrantType("sms");
        body.setPhoneNumber(phone);
        body.setSmsCode("1234");
        return body;
    }
}
