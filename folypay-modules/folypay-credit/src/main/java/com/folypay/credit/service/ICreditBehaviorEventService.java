package com.folypay.credit.service;

import com.folypay.credit.domain.bo.CreditBehaviorEventBatchBo;
import com.folypay.credit.domain.vo.CreditBehaviorEventReceiptVo;

import java.time.LocalDateTime;

/**
 * 结构化申请行为事件接收与保留期管理服务。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
public interface ICreditBehaviorEventService {

    /**
     * 接收一个行为事件批次：校验采集开关、授权、事件类型，按批次与事件编号幂等写入。
     *
     * @param applyNo 授信申请编号
     * @param batch   行为事件批次
     * @return 接收回执
     */
    CreditBehaviorEventReceiptVo ingest(String applyNo, CreditBehaviorEventBatchBo batch);

    /**
     * 清理超过保留期的行为事件。
     *
     * @param now 当前时间
     * @return 清理条数
     */
    int cleanupExpired(LocalDateTime now);
}
