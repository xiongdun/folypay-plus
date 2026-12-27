package com.folypay.credit.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.credit.admin.controller.CreditAuditAdminController;
import com.folypay.credit.admin.controller.CreditCollectionAdminController;
import com.folypay.credit.admin.controller.CreditCustomerAdminController;
import com.folypay.credit.admin.controller.CreditGrantAdminController;
import com.folypay.credit.admin.controller.CreditIntakeAdminController;
import com.folypay.credit.admin.controller.CreditProductRiskConfigController;
import com.folypay.credit.admin.controller.CreditVerificationAdminController;
import com.folypay.credit.admin.controller.CreditLineAdminController;
import com.folypay.credit.admin.controller.CreditLoanAdminController;
import com.folypay.credit.admin.controller.CreditProductAdminController;
import com.folypay.credit.admin.controller.CreditRepayAdminController;
import com.folypay.credit.admin.mapper.CreditCollectionAdminMapper;
import com.folypay.credit.admin.service.CreditRemoteSummaryService;
import com.folypay.credit.admin.service.CreditCollectionAdminService;
import com.folypay.credit.controller.PaymentOrderController;
import com.folypay.credit.core.impl.DubboRiskServiceImpl;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.notify.MallNotifyDeliveryService;
import org.apache.dubbo.config.annotation.DubboReference;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 权限/日志/数据范围/跨服务超时注解扫描，防止新增管理接口绕过既有安全约定。
 */
class CreditAdminSecurityContractTest {

    @Test
    void everyAdminEndpointHasExplicitPermissionAndEveryWriteHasOperationLog() {
        List<Class<?>> controllers = List.of(CreditProductAdminController.class, CreditCustomerAdminController.class,
            CreditIntakeAdminController.class, CreditGrantAdminController.class, CreditLineAdminController.class,
            CreditLoanAdminController.class, CreditRepayAdminController.class, CreditCollectionAdminController.class,
            CreditAuditAdminController.class, CreditProductRiskConfigController.class,
            CreditVerificationAdminController.class, PaymentOrderController.class);
        for (Class<?> controller : controllers) {
            RequestMapping root = controller.getAnnotation(RequestMapping.class);
            assertNotNull(root, controller.getSimpleName() + " 缺少 @RequestMapping");
            String basePath = String.join(",", root.value());
            assertFalse(basePath.matches("(?i).*(updateStatus|generic|force).*"), controller.getSimpleName());
            for (Method method : controller.getDeclaredMethods()) {
                boolean endpoint = method.isAnnotationPresent(GetMapping.class)
                    || method.isAnnotationPresent(PostMapping.class)
                    || method.isAnnotationPresent(PutMapping.class);
                if (!endpoint) {
                    continue;
                }
                SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
                assertNotNull(permission, controller.getSimpleName() + "#" + method.getName() + " 缺少 @SaCheckPermission");
                assertTrue(permission.value().length > 0 && permission.value()[0].startsWith("credit:"),
                    "权限标识必须以 credit: 开头: " + method.getName());
                if (method.isAnnotationPresent(PostMapping.class)) {
                    assertNotNull(method.getAnnotation(Log.class),
                        "管理写接口缺少操作日志: " + controller.getSimpleName() + "#" + method.getName());
                }
                assertFalse(String.join(" ", method.getName()).matches("(?i).*(forceSuccess|setStatus|updateStatus).*"));
            }
        }
    }

    @Test
    void adminQueriesAndCommandsCarryExplicitCreateDeptAndOwnerDataScope() {
        List<Class<?>> mappers = List.of(CreditProductMapper.class, CreditCustomerMapper.class, CreditApplyMapper.class, CreditLineMapper.class,
            LoanApplyMapper.class, LoanContractMapper.class, RepayApplyMapper.class, RepayScheduleMapper.class,
            RepayRecordMapper.class, CollectionRecordMapper.class, CustomerInfoMapper.class, CreditCollectionAdminMapper.class);
        for (Class<?> mapper : mappers) {
            int annotated = 0;
            for (Method method : mapper.getDeclaredMethods()) {
                DataPermission permission = method.getAnnotation(DataPermission.class);
                if (permission == null) {
                    continue;
                }
                annotated++;
                boolean dept = false;
                boolean owner = false;
                for (DataColumn column : permission.value()) {
                    String keys = String.join(",", column.key());
                    String values = String.join(",", column.value());
                    if (keys.contains("deptName") && values.contains("create_dept")) {
                        dept = true;
                    }
                    if (keys.contains("userName") && values.contains("create_by")) {
                        owner = true;
                    }
                }
                assertTrue(dept && owner, "数据范围必须同时覆盖 create_dept 与 create_by: " + mapper.getSimpleName()
                    + "#" + method.getName());
            }
            assertTrue(annotated > 0, "Mapper 缺少数据范围查询方法: " + mapper.getSimpleName());
        }
    }

    @Test
    void crossServiceReferencesHaveBoundedTimeoutAndZeroAutomaticRetry() throws Exception {
        assertReference(CreditRemoteSummaryService.class.getDeclaredField("remoteRiskService"), 1200, 0);
        assertReference(CreditRemoteSummaryService.class.getDeclaredField("remoteMallService"), 1200, 0);
        assertReference(DubboRiskServiceImpl.class.getDeclaredField("remoteRiskService"), 15000, 0);
        assertReference(MallNotifyDeliveryService.class.getDeclaredField("remoteMallService"), 3000, 0);
        assertReference(CreditCollectionAdminService.class.getDeclaredField("remoteFileService"), 1200, 0);
    }

    private static void assertReference(Field field, int timeout, int retries) {
        DubboReference reference = field.getAnnotation(DubboReference.class);
        assertNotNull(reference, "缺少 DubboReference: " + field.getName());
        assertTrue(reference.timeout() > 0 && reference.timeout() <= timeout,
            "跨服务超时未设置或过大: " + field.getName());
        assertTrue(reference.retries() == retries, "跨服务自动重试必须为 0: " + field.getName());
    }
}
