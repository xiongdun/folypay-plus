package com.folypay.auth.store;

import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import lombok.Data;

import java.util.List;

/** 门店双阶段登录 REST 模型。 */
public final class StoreAuthModels {
    private StoreAuthModels() {
    }

    @Data
    public static class LoginRequest {
        private String username;
        private String password;
        private String clientId;
    }

    @Data
    public static class LoginResponse {
        private String loginContext;
        private long expiresIn;
        private Long employeeId;
        private String employeeName;
        private List<RemoteStoreEmployeeAuthVo.StoreOption> stores;
        private boolean selectionRequired;
    }

    @Data
    public static class SelectStoreRequest {
        private String loginContext;
        private Long storeId;
        private String clientId;
    }

    @Data
    public static class StoreSessionResponse {
        private String accessToken;
        private long expireIn;
        private Long employeeId;
        private Long storeId;
        private String clientType;
    }
}
