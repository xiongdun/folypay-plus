package com.folypay.mall.store.dubbo;

import com.folypay.mall.api.RemoteStoreEmployeeService;
import com.folypay.mall.api.domain.store.RemoteStoreAccessVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;
import com.folypay.mall.api.domain.store.RemoteStoreUploadSessionVo;
import com.folypay.mall.store.service.StoreEmployeeService;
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
}
