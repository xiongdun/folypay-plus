package com.folypay.mall.store.dubbo;

import com.folypay.mall.api.RemoteStoreEmployeeService;
import com.folypay.mall.api.domain.store.RemoteStoreAccessVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;
import com.folypay.mall.api.domain.store.RemoteStoreUploadSessionVo;
import com.folypay.mall.store.service.StoreEmployeeService;
import com.folypay.mall.store.service.StoreAuditService;
import com.folypay.mall.store.service.StoreSession;
import com.folypay.mall.store.service.StoreUploadService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.stereotype.Service;

/** 门店员工与上传会话远程提供方。 */
@Service
@DubboService
@RequiredArgsConstructor
public class RemoteStoreEmployeeServiceImpl implements RemoteStoreEmployeeService {
    private final StoreEmployeeService employeeService;
    private final StoreUploadService uploadService;
    private final StoreAuditService auditService;

    @Override
    public RemoteStoreEmployeeAuthVo authenticate(RemoteStoreEmployeeLoginBo request) {
        return employeeService.authenticate(request);
    }

    @Override
    public RemoteStoreAccessVo validateStoreAccess(Long employeeId, Long storeId) {
        return employeeService.validateStoreAccess(employeeId, storeId);
    }

    @Override
    public RemoteStoreUploadSessionVo validateUploadSession(String uploadSession, String orderNo, String action) {
        return uploadService.validate(uploadSession, orderNo, action);
    }

    @Override
    public boolean validateWorkbenchFileAccess(Long employeeId, Long storeId, String orderNo, String resourceRef) {
        return employeeService.validateWorkbenchFileAccess(employeeId, storeId, orderNo, resourceRef);
    }

    @Override
    public void recordAuthAudit(Long employeeId, Long storeId, String action, String detail) {
        if (!"STORE_LOGIN".equals(action) && !"STORE_SELECT".equals(action)) {
            throw new com.folypay.common.core.exception.ServiceException("不支持的门店认证审计动作");
        }
        auditService.record(new StoreSession(employeeId, storeId, java.util.Set.of()), null, null,
            action, null, null, "STORE_LOGIN".equals(action) ? "TEMP_CONTEXT" : "ACTIVE", null, detail);
    }
}
