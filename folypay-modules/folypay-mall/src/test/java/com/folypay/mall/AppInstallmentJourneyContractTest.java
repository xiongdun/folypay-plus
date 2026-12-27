package com.folypay.mall;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.mall.controller.AppInstallmentJourneyController;
import com.folypay.mall.controller.AppPurchaseCreditController;
import com.folypay.mall.domain.MallInstallmentDraft;
import com.folypay.mall.domain.MallInstallmentSubmission;
import com.folypay.mall.domain.bo.AppCreditBehaviorReportBo;
import com.folypay.mall.domain.bo.AppCreditDeviceReportBo;
import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.junit.jupiter.api.Assertions.*;

/** 客户登录、路由前缀、敏感字段和版本字段的结构契约。 */
class AppInstallmentJourneyContractTest {

    @Test
    void controllerRequiresLoginAtClassLevelAndUsesDedicatedPrefix() {
        assertNotNull(AppInstallmentJourneyController.class.getAnnotation(SaCheckLogin.class));
        assertArrayEquals(new String[]{"/app/installment"},
            AppInstallmentJourneyController.class.getAnnotation(RequestMapping.class).value());
    }

    @Test
    void customerSignalProxyEndpointsRequireLoginAndRejectEmptyPayload() throws NoSuchMethodException {
        assertNotNull(AppPurchaseCreditController.class.getAnnotation(SaCheckLogin.class));
        assertNotNull(AppInstallmentJourneyController.class.getMethod("reportDevice", String.class,
            AppCreditDeviceReportBo.class).getAnnotation(PostMapping.class));
        assertNotNull(AppInstallmentJourneyController.class.getMethod("reportBehaviorEvents", String.class,
            AppCreditBehaviorReportBo.class).getAnnotation(PostMapping.class));
        assertNotNull(AppPurchaseCreditController.class.getMethod("reportDevice", String.class,
            AppCreditDeviceReportBo.class).getAnnotation(PostMapping.class));
        assertNotNull(AppPurchaseCreditController.class.getMethod("reportBehaviorEvents", String.class,
            AppCreditBehaviorReportBo.class).getAnnotation(PostMapping.class));
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            assertFalse(validator.validate(new AppCreditDeviceReportBo()).isEmpty());
            assertFalse(validator.validate(new AppCreditBehaviorReportBo()).isEmpty());
        }
    }

    @Test
    void sensitivePayloadsAreEncryptedAndVersionsAreOptimisticLocked() throws NoSuchFieldException {
        assertNotNull(MallInstallmentDraft.class.getDeclaredField("content").getAnnotation(EncryptField.class));
        assertNotNull(MallInstallmentDraft.class.getDeclaredField("version").getAnnotation(Version.class));
        assertNotNull(MallInstallmentSubmission.class.getDeclaredField("requestPayload").getAnnotation(EncryptField.class));
        assertNotNull(MallInstallmentSubmission.class.getDeclaredField("version").getAnnotation(Version.class));
    }

    @Test
    void submitValidationDoesNotRequireServerManagedProductOrAmount() {
        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
        bo.setRequestId("REQ1");
        RemoteApplyMessage application = new RemoteApplyMessage();
        application.setHeader(new ApplyHeader());
        application.setApplyInfo(new ApplyInfo());
        application.setCustomerInfo(new CustomerBasicInfo());
        bo.setApplication(application);

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            assertTrue(validator.validate(bo).isEmpty());
        }
    }
}
