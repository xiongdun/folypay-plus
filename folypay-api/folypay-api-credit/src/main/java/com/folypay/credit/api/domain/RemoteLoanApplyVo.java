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
     * 借据编号(放款成功时生成)
     */
    private String billNo;

    /**
     * 用信结果(ACCEPTED已受理 DUPLICATE重复用信)
     */
    private String status;

    /**
     * 是否重复用信(幂等命中)
     */
    private Boolean duplicated;

    /**
     * 提示信息
     */
    private String message;

}
