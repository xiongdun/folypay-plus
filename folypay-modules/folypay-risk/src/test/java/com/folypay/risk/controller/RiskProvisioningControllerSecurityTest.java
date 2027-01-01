package com.folypay.risk.controller;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.MergedVariableSetResult;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.ProvisionResult;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.StagedProvisionResult;
import com.folypay.risk.service.CoreVariableInitializationService;
import com.folypay.risk.service.FraudVariableInitializationService;
import com.folypay.risk.service.FraudVariableInitializationService.InitializationResult;
import com.folypay.risk.service.RiskProvisioningStatusService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("风控基础资产初始化入口权限与参数校验")
class RiskProvisioningControllerSecurityTest {

    private static final String VALID_PROVISION_BODY = """
        {
          "submitter": "submitter",
          "releaseApprover": "approver",
          "releaseApprovalOpinion": "approved",
          "modelRegistration": {"developerId": 71},
          "modelApproval": {"approverId": 72, "opinion": "approved"},
          "independentValidation": {"validationNo": "VAL-1"},
          "strategyApproval": {"approver": "strategy-approver", "opinion": "approved"},
          "regressionSamples": [{"sampleId": "S1", "variables": {"applyAmount": 1000}, "expectedNodeIds": ["N1"]}],
          "allowedDifferenceRate": 0.01
        }
        """;

    @BeforeAll
    static void initializeSaTokenContext() {
        SaManager.setSaTokenContext(new SaTokenContextForSpringInJakartaServlet());
    }

    @Test
    void anonymousRequestsAreRejectedBeforeServices() {
        FraudVariableInitializationService fraudService = mock(FraudVariableInitializationService.class);
        FirstBatchCreditAdmissionProvisioningService admissionService =
            mock(FirstBatchCreditAdmissionProvisioningService.class);
        MockMvc mockMvc = mvc(fraudService, admissionService, false);

        Exception fraudError = assertThrows(Exception.class,
            () -> mockMvc.perform(post("/provisioning/fraud-variables/initialize")));
        assertInstanceOf(NotLoginException.class, rootCause(fraudError, NotLoginException.class));

        Exception admissionError = assertThrows(Exception.class, () -> mockMvc.perform(
            post("/provisioning/credit-admission").contentType(MediaType.APPLICATION_JSON)
                .content(VALID_PROVISION_BODY)));
        assertInstanceOf(NotLoginException.class, rootCause(admissionError, NotLoginException.class));
        verify(fraudService, never()).initialize();
        verify(admissionService, never()).provision(any());
    }

    @Test
    void fraudVariableInitializationRequiresPublishPermission() throws Exception {
        FraudVariableInitializationService service = mock(FraudVariableInitializationService.class);
        FirstBatchCreditAdmissionProvisioningService admissionService =
            mock(FirstBatchCreditAdmissionProvisioningService.class);
        when(service.initialize()).thenReturn(new InitializationResult(Map.of(), Map.of(), 1L, "hash"));

        withPermissions(List.of("risk:variable:query"), () -> {
            Exception error = assertThrows(Exception.class,
                () -> mvc(service, admissionService, true)
                    .perform(post("/provisioning/fraud-variables/initialize")));
            assertInstanceOf(NotPermissionException.class, rootCause(error, NotPermissionException.class));
            verify(service, never()).initialize();
        });

        withPermissions(List.of("risk:variable:publish"), () -> {
            mvc(service, admissionService, true)
                .perform(post("/provisioning/fraud-variables/initialize"))
                .andExpect(status().isOk());
            verify(service).initialize();
        });
    }

    @Test
    void creditAdmissionInitializationRequiresBothStrategyApproveAndModelDeploy() throws Exception {
        FraudVariableInitializationService fraudService = mock(FraudVariableInitializationService.class);
        FirstBatchCreditAdmissionProvisioningService service =
            mock(FirstBatchCreditAdmissionProvisioningService.class);
        when(service.provision(any())).thenReturn(provisionResult());

        withPermissions(List.of("risk:strategy:approve"), () -> {
            Exception error = assertThrows(Exception.class, () -> mvc(fraudService, service, true).perform(
                post("/provisioning/credit-admission").contentType(MediaType.APPLICATION_JSON)
                    .content(VALID_PROVISION_BODY)));
            assertInstanceOf(NotPermissionException.class, rootCause(error, NotPermissionException.class));
            verify(service, never()).provision(any());
        });

        withPermissions(List.of("risk:strategy:approve", "risk:model:deploy"), () -> {
            mvc(fraudService, service, true)
                .perform(post("/provisioning/credit-admission").contentType(MediaType.APPLICATION_JSON)
                    .content(VALID_PROVISION_BODY))
                .andExpect(status().isOk());
            verify(service).provision(any());
        });
    }

    @Test
    void invalidProvisionRequestIsRejectedBeforeService() throws Exception {
        FraudVariableInitializationService fraudService = mock(FraudVariableInitializationService.class);
        FirstBatchCreditAdmissionProvisioningService service =
            mock(FirstBatchCreditAdmissionProvisioningService.class);

        withPermissions(List.of("risk:strategy:approve", "risk:model:deploy"), () ->
            mvc(fraudService, service, true)
                .perform(post("/provisioning/credit-admission").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"submitter\":\"submitter\"}"))
                .andExpect(status().isBadRequest()));
        verify(service, never()).provision(any());
    }

    @Test
    void coreInitializationRequiresPublishAndStatusRequiresReadPermission() throws Exception {
        FraudVariableInitializationService fraudService = mock(FraudVariableInitializationService.class);
        CoreVariableInitializationService coreService = mock(CoreVariableInitializationService.class);
        FirstBatchCreditAdmissionProvisioningService admissionService =
            mock(FirstBatchCreditAdmissionProvisioningService.class);
        RiskProvisioningStatusService statusService = mock(RiskProvisioningStatusService.class);
        when(coreService.initialize()).thenReturn(new CoreVariableInitializationService.InitializationResult(
            Map.of(), Map.of(), Map.of()));
        when(statusService.queryStatus()).thenReturn(new RiskProvisioningStatusService.ProvisioningStatus(
            new RiskProvisioningStatusService.CatalogStatus(61, 61, 61, 0, 1, 1, true),
            new RiskProvisioningStatusService.CatalogStatus(19, 5, 5, 5, 2, 0, false)));

        withPermissions(List.of("risk:variable:query"), () -> {
            Exception error = assertThrows(Exception.class, () ->
                mvc(fraudService, coreService, admissionService, statusService, true)
                    .perform(post("/provisioning/core-variables/initialize")));
            assertInstanceOf(NotPermissionException.class, rootCause(error, NotPermissionException.class));
            verify(coreService, never()).initialize();
            mvc(fraudService, coreService, admissionService, statusService, true)
                .perform(get("/provisioning/status"))
                .andExpect(status().isOk());
            verify(statusService).queryStatus();
        });

        withPermissions(List.of("risk:variable:publish"), () -> {
            mvc(fraudService, coreService, admissionService, statusService, true)
                .perform(post("/provisioning/core-variables/initialize"))
                .andExpect(status().isOk());
            verify(coreService).initialize();
        });
    }

    @Test
    void mergedVariableInitializationRequiresPublishPermission() throws Exception {
        FraudVariableInitializationService fraudService = mock(FraudVariableInitializationService.class);
        FirstBatchCreditAdmissionProvisioningService service =
            mock(FirstBatchCreditAdmissionProvisioningService.class);
        when(service.initializeCreditAdmissionMergedVariables())
            .thenReturn(new MergedVariableSetResult(1L, "V2", "h".repeat(64), 79));

        withPermissions(List.of("risk:variable:query"), () -> {
            Exception error = assertThrows(Exception.class, () -> mvc(fraudService, service, true)
                .perform(post("/provisioning/credit-admission/merged-variables")));
            assertInstanceOf(NotPermissionException.class, rootCause(error, NotPermissionException.class));
            verify(service, never()).initializeCreditAdmissionMergedVariables();
        });
        withPermissions(List.of("risk:variable:publish"), () -> {
            mvc(fraudService, service, true)
                .perform(post("/provisioning/credit-admission/merged-variables"))
                .andExpect(status().isOk());
            verify(service).initializeCreditAdmissionMergedVariables();
        });
    }

    @Test
    void stagedCreditInitializationRequiresBothPermissionsAndForwardsFraudModelVersion() throws Exception {
        FraudVariableInitializationService fraudService = mock(FraudVariableInitializationService.class);
        FirstBatchCreditAdmissionProvisioningService service =
            mock(FirstBatchCreditAdmissionProvisioningService.class);
        when(service.provisionWithFraudStage(any(), any())).thenReturn(new StagedProvisionResult(
            1L, "V2", "h".repeat(64), 7101L, 2L, 3L, 4L, "m".repeat(64), 5L, 6L, "V3", "s".repeat(64),
            8L, "REL-CREDIT-ADMISSION-V3-FRAUD-STAGE-SHADOW", true));
        String body = VALID_PROVISION_BODY.replace("\"allowedDifferenceRate\": 0.01",
            "\"allowedDifferenceRate\": 0.01, \"fraudModelVersionId\": 7101");

        withPermissions(List.of("risk:strategy:approve"), () -> {
            Exception error = assertThrows(Exception.class, () -> mvc(fraudService, service, true)
                .perform(post("/provisioning/credit-admission/with-fraud-stage")
                    .contentType(MediaType.APPLICATION_JSON).content(body)));
            assertInstanceOf(NotPermissionException.class, rootCause(error, NotPermissionException.class));
            verify(service, never()).provisionWithFraudStage(any(), any());
        });
        withPermissions(List.of("risk:model:deploy"), () -> {
            Exception error = assertThrows(Exception.class, () -> mvc(fraudService, service, true)
                .perform(post("/provisioning/credit-admission/with-fraud-stage")
                    .contentType(MediaType.APPLICATION_JSON).content(body)));
            assertInstanceOf(NotPermissionException.class, rootCause(error, NotPermissionException.class));
            verify(service, never()).provisionWithFraudStage(any(), any());
        });
        withPermissions(List.of("risk:strategy:approve", "risk:model:deploy"), () -> {
            mvc(fraudService, service, true)
                .perform(post("/provisioning/credit-admission/with-fraud-stage")
                    .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
            verify(service).provisionWithFraudStage(any(), org.mockito.ArgumentMatchers.eq(7101L));
        });
        withPermissions(List.of("risk:strategy:approve", "risk:model:deploy"), () ->
            mvc(fraudService, service, true)
                .perform(post("/provisioning/credit-admission/with-fraud-stage")
                    .contentType(MediaType.APPLICATION_JSON).content("{\"submitter\":\"submitter\"}"))
                .andExpect(status().isBadRequest()));
    }

    private MockMvc mvc(FraudVariableInitializationService fraudService,
                        FirstBatchCreditAdmissionProvisioningService admissionService,
                        boolean authenticated) {
        return mvc(fraudService, mock(CoreVariableInitializationService.class), admissionService,
            mock(RiskProvisioningStatusService.class), authenticated);
    }

    private MockMvc mvc(FraudVariableInitializationService fraudService,
                        CoreVariableInitializationService coreService,
                        FirstBatchCreditAdmissionProvisioningService admissionService,
                        RiskProvisioningStatusService statusService,
                        boolean authenticated) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        var builder = MockMvcBuilders.standaloneSetup(
            new RiskProvisioningController(fraudService, coreService, admissionService, statusService))
            .setValidator(validator);
        if (authenticated) {
            builder.addInterceptors(new HandlerInterceptor() {
                @Override
                public boolean preHandle(jakarta.servlet.http.HttpServletRequest request,
                                         jakarta.servlet.http.HttpServletResponse response, Object handler) {
                    StpUtil.login(1001L);
                    return true;
                }
            }, new SaInterceptor());
        } else {
            builder.addInterceptors(new SaInterceptor());
        }
        return builder.build();
    }

    private void withPermissions(List<String> permissions, ThrowingRunnable action) throws Exception {
        StpInterface original = SaManager.getStpInterface();
        StpInterface granted = mock(StpInterface.class);
        when(granted.getPermissionList(any(), anyString())).thenReturn(permissions);
        SaManager.setStpInterface(granted);
        try {
            action.run();
        } finally {
            SaManager.setStpInterface(original);
        }
    }

    private ProvisionResult provisionResult() {
        return new ProvisionResult(1L, "V1", "variable-set-hash", 2L, 3L, 4L, "model-hash",
            5L, 6L, "V2", "strategy-hash", 7L, "REL-CREDIT-ADMISSION-V2-SHADOW", true);
    }

    private Throwable rootCause(Throwable throwable, Class<? extends Throwable> expected) {
        Throwable current = throwable;
        while (current != null && !expected.isInstance(current)) {
            current = current.getCause();
        }
        return current;
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
