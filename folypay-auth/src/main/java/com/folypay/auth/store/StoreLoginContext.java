package com.folypay.auth.store;

import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** auth 内部短期登录上下文，不包含密码或 FOAL 凭证。 */
@Data
public class StoreLoginContext implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private RemoteStoreEmployeeAuthVo authentication;
    private LocalDateTime expireAt;
}
