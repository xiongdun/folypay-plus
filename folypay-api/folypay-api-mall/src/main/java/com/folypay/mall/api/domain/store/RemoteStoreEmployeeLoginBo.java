package com.folypay.mall.api.domain.store;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 门店员工认证请求，密码仅用于本次远程调用，禁止持久化或写日志。 */
@Data
public class RemoteStoreEmployeeLoginBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String username;
    private String password;
}
