package com.folypay.credit.service;

import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;

/**
 * 商城客户设备基础信号与结构化申请行为事件上报服务。
 *
 * @author xiongdun
 * @since 2026/12/27
 */
public interface ICreditCustomerSignalService {

    /**
     * 校验订单、申请与商城客户归属后保存设备基础信号。
     *
     * @param request 商城代理的设备上报命令
     * @return 设备上报回执
     */
    RemoteCreditDeviceReportResult reportDevice(RemoteCreditDeviceReportBo request);

    /**
     * 校验归属并解析申请有效行为授权后，幂等写入行为事件批次。
     *
     * @param request 商城代理的行为事件上报命令
     * @return 行为事件接收回执
     */
    RemoteCreditBehaviorReceiptVo reportBehaviorEvents(RemoteCreditBehaviorReportBo request);
}
