package com.folypay.credit.service;

import com.folypay.credit.api.domain.RemoteInstallmentIntakeBo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;

/**
 * 授信申请进件受理 服务层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface ICreditIntakeService {

    /**
     * 进件受理: 幂等校验 -> 自然人复用/建档 -> 申请与业务档案落库 -> 分类型明细落库
     * -> 原始报文快照 -> 同事务保存风险Outbox -> 提交后触发风险决策
     *
     * @param message 进件报文
     * @return 受理结果(applyNo/customerId/applyId/受理状态)
     */
    RemoteApplyResult applyCredit(RemoteApplyMessage message);

    /** 按requestId幂等补全原申请，不新建申请或风险请求。 */
    RemoteApplyResult submitInstallmentIntake(RemoteInstallmentIntakeBo request);

    /** 按订单、申请、客户和requestId查询首次正式提交事实。 */
    RemoteApplyResult getInstallmentIntake(String mallOrderNo, String creditApplyNo, Long customerId, String requestId);

}
