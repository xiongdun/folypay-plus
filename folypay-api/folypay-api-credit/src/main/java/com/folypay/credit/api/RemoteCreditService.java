package com.folypay.credit.api;

import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditLine;
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.RemoteLoanContract;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;

/**
 * 信贷服务远程接口
 *
 * 预留 Dubbo 契约, 后续在此定义跨服务调用的远程方法, 并由 credit 服务的 dubbo 包实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RemoteCreditService {

    /**
     * 服务连通性检测
     *
     * @return 服务标识与状态信息
     */
    String ping();

    /**
     * 根据授信合同ID查询额度账户
     *
     * @param creditContractId 授信合同ID
     * @return 额度账户信息
     */
    RemoteCreditLine getLineByContractId(Long creditContractId);

    /**
     * 根据借据编号查询用信合同(借据)
     *
     * @param billNo 借据编号
     * @return 用信合同信息
     */
    RemoteLoanContract getLoanByBillNo(String billNo);

    /**
     * 授信申请进件受理
     *
     * @param message 进件报文(报文头/申请要素/客户/地址/工作/银行/影像/设备/征信)
     * @return 受理结果(applyNo/customerId/applyId/受理状态)
     */
    RemoteApplyResult applyCredit(RemoteApplyMessage message);

    /**
     * 幂等执行风险处置；重复请求返回原回执，不重复产生额度流水或催收记录。
     *
     * @param command 处置命令
     * @return 执行回执，拒绝时状态为 REJECTED
     */
    RemoteCreditActionVo executeRiskAction(RemoteCreditActionBo command);

    /** 按原处置请求号查询执行状态，用于超时恢复和对账。 */
    RemoteCreditActionVo getRiskAction(String actionRequestId);

    /**
     * 用信申请(商城分期交付触发)
     *
     * @param request 用信请求(授信合同号/商城订单号/用信金额/期数)
     * @return 受理结果(用信申请ID/借据编号/受理状态)
     */
    RemoteLoanApplyVo applyLoan(RemoteLoanApplyBo request);

}
