package com.folypay.mall.store.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.system.api.model.LoginUser;
import org.springframework.stereotype.Component;

/** 从独立门店 Sa-Token 会话读取上下文。 */
@Component
public class StoreSessionProvider {
    public StoreSession current() {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || !"store_user".equals(user.getUserType())
            || !"STORE_PC".equals(user.getDeviceType()) || user.getDeptId() == null) {
            throw new ServiceException("门店会话无效");
        }
        return new StoreSession(user.getUserId(), user.getDeptId(), user.getMenuPermission());
    }
}
