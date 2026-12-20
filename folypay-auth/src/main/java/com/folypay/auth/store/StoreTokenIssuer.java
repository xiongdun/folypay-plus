package com.folypay.auth.store;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.api.domain.store.RemoteStoreAccessVo;
import com.folypay.system.api.model.LoginUser;
import org.springframework.stereotype.Component;

import java.util.Set;

/** 独立门店客户端 Sa-Token 签发器，不包含任何渠道密钥。 */
@Component
public class StoreTokenIssuer {
    public static final String CLIENT_TYPE = "STORE_PC";
    public static final String USER_TYPE = "store_user";

    /** 以员工为登录主体、门店为数据域签发客户端令牌。 */
    public StoreAuthModels.StoreSessionResponse issue(RemoteStoreAccessVo access, String clientId) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(access.getEmployeeId());
        loginUser.setUsername(access.getEmployeeName());
        loginUser.setNickname(access.getEmployeeName());
        loginUser.setDeptId(access.getStoreId());
        loginUser.setDeptName(access.getStoreName());
        loginUser.setUserType(USER_TYPE);
        loginUser.setClientKey(clientId);
        loginUser.setDeviceType(CLIENT_TYPE);
        loginUser.setMenuPermission(access.getPermissions() == null ? Set.of() : access.getPermissions());
        LoginHelper.login(loginUser, new SaLoginParameter().setDeviceType(CLIENT_TYPE)
            .setExtra(LoginHelper.CLIENT_KEY, clientId)
            .setExtra("storeId", access.getStoreId()).setExtra("clientType", CLIENT_TYPE));
        StoreAuthModels.StoreSessionResponse response = new StoreAuthModels.StoreSessionResponse();
        response.setAccessToken(StpUtil.getTokenValue());
        response.setExpireIn(StpUtil.getTokenTimeout());
        response.setEmployeeId(access.getEmployeeId());
        response.setStoreId(access.getStoreId());
        response.setClientType(CLIENT_TYPE);
        return response;
    }
}
