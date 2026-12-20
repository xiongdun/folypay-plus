package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 远程用信申请结果
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Data
public class RemoteLoanApplyVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用信申请ID
     */
    private Long loanApplyId;

    /**
     * 用信申请编号
     */
    private String applyNo;

    /**
     * 用信请求编号
     */
    private String loanRequestId;

    /**
     * 借据编号(仅最终放款成功返回)
     */
    private String billNo;

    /**
     * 用信结果(ACCEPTED处理中 SUCCESS放款成功 REJECTED已拒绝 NOT_FOUND不存在)
     */
    private String status;

    /**
     * 信贷流程状态
     */
    private String processStatus;

    /**
     * 信贷业务状态
     */
    private String bizStatus;

    /**
     * 是否重复用信(幂等命中)
     */
    private Boolean duplicated;

    /**
     * 提示信息
     */
    private String message;

}
