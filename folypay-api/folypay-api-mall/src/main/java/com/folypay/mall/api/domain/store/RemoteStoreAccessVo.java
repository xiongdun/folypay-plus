package com.folypay.mall.api.domain.store;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Set;

/** 员工在当前门店的有效访问权限。 */
@Data
public class RemoteStoreAccessVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private boolean allowed;
    private Long employeeId;
    private Long storeId;
    private String employeeName;
    private String storeName;
    private Set<String> permissions;
}
