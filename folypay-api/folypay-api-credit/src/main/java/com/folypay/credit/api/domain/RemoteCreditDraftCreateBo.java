package com.folypay.credit.api.domain;

import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 版本化分期授信草稿创建命令。
 * customerUserId 是商城登录客户账户ID，与 credit 内部自然人客户ID不同。
 */
@Data
public class RemoteCreditDraftCreateBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 商城生成的下单/建草稿稳定请求号。 */
    private String requestId;
    /** 商城登录客户账户ID，用于业务归属和后续客户确认校验。 */
    private Long customerUserId;
    /** 商城订单编号，同一客户订单只有一个版本化授信申请。 */
    private String mallOrderNo;
    /** 申请要素、客户基本资料及可选资料分区，不触发最终风控。 */
    private RemoteApplyMessage application;
}
