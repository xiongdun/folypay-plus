package com.folypay.mall.api;

import com.folypay.mall.api.domain.store.RemoteStoreAccessVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;
import com.folypay.mall.api.domain.store.RemoteStoreUploadSessionVo;

/** auth 与 resource 使用的门店身份和公开上传会话契约。 */
public interface RemoteStoreEmployeeService {

    /** 验证员工凭证并返回启用门店，失败时抛出业务异常且不记录密码。 */
    RemoteStoreEmployeeAuthVo authenticate(RemoteStoreEmployeeLoginBo request);

    /** 再次校验选店或逐请求门店权限，停用门店不得继续写入。 */
    RemoteStoreAccessVo validateStoreAccess(Long employeeId, Long storeId);

    /** 校验公开上传会话、绑定订单和动作，不返回完整订单或客户资料。 */
    RemoteStoreUploadSessionVo validateUploadSession(String uploadSession, String orderNo, String action);

    /** 校验门店 PC 员工是否有权读取同一门店订单的受控影像。 */
    boolean validateWorkbenchFileAccess(Long employeeId, Long storeId, String orderNo, String resourceRef);

    /** auth 登录/选店成功后记录脱敏审计，不接收密码或令牌。 */
    void recordAuthAudit(Long employeeId, Long storeId, String action, String detail);
}
