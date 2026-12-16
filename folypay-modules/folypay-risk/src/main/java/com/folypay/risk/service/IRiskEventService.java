package com.folypay.risk.service;

import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.bo.RiskEventBo;

/**
 * 风险事件持久化服务。
 */
public interface IRiskEventService {

    /** 按全局事件编号查询 */
    RiskEvent queryByEventId(String eventId);

    /** 新增事件接收记录并返回已保存实体，保存失败返回null。 */
    RiskEvent insertByBo(RiskEventBo bo);
}
