package com.folypay.mall.api.domain.store;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** 员工认证结果，只包含建立临时登录上下文所需的门店摘要。 */
@Data
public class RemoteStoreEmployeeAuthVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long employeeId;
    private String employeeName;
    private List<StoreOption> stores;

    /** 可选门店摘要。 */
    @Data
    public static class StoreOption implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long storeId;
        private String storeName;
        /** 门店地址展示文本。 */
        private String address;
    }
}
