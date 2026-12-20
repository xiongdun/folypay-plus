package com.folypay.credit.admin.domain.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 进件恢复专用命令。只允许对原申请/原 Outbox 请求号恢复。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CreditIntakeRecoverBo extends CreditAdminCommandBo {

    @Serial
    private static final long serialVersionUID = 1L;
}
