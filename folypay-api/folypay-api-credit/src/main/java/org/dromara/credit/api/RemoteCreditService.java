package org.dromara.credit.api;

import org.dromara.credit.api.domain.RemoteCreditLine;
import org.dromara.credit.api.domain.RemoteLoanContract;
import org.dromara.credit.api.domain.apply.RemoteApplyMessage;
import org.dromara.credit.api.domain.apply.RemoteApplyResult;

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

}
