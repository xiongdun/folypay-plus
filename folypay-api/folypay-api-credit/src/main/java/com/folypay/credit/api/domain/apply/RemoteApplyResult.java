package com.folypay.credit.api.domain.apply;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 进件受理结果
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class RemoteApplyResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 授信申请ID
     */
    private Long applyId;

    /**
     * 授信申请编号
     */
    private String applyNo;

    /**
     * 自然人客户ID(稳定主档)
     */
    private Long customerId;

    /** 分期正式提交稳定请求号；首次创建进件时为空。 */
    private String requestId;

    /**
     * 受理状态(ACCEPTED已受理 DUPLICATE重复进件)
     */
    private String status;

    /**
     * 是否重复进件(幂等命中)
     */
    private Boolean duplicated;

    /**
     * 提示信息
     */
    private String message;

    /**
     * 构造受理成功结果
     */
    public static RemoteApplyResult accepted(Long applyId, String applyNo, Long customerId, boolean duplicated) {
        RemoteApplyResult result = new RemoteApplyResult();
        result.setApplyId(applyId);
        result.setApplyNo(applyNo);
        result.setCustomerId(customerId);
        result.setDuplicated(duplicated);
        result.setStatus(duplicated ? "DUPLICATE" : "ACCEPTED");
        result.setMessage(duplicated ? "重复进件,返回首次受理结果" : "进件受理成功");
        return result;
    }

}
