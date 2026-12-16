package com.folypay.credit.service;

import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;

/** credit 风险处置幂等执行与查询。 */
public interface ICreditRiskActionService {
    /** 执行命令，重复 actionRequestId 返回原回执。 */
    RemoteCreditActionVo execute(RemoteCreditActionBo command);
    /** 按原请求号查询回执。 */
    RemoteCreditActionVo query(String actionRequestId);
}
