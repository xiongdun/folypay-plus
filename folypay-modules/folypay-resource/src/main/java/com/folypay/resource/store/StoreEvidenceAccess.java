package com.folypay.resource.store;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 门店影像短期访问授权，仅保存订单与密文对象引用，不保存明文。 */
@Data
public class StoreEvidenceAccess implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String orderNo;
    private String resourceRef;
}
