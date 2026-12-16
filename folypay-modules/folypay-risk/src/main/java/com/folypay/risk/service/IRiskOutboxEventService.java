package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskOutboxEventBo;
import com.folypay.risk.domain.vo.RiskOutboxEventVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险 Outbox 事件服务。
 */
public interface IRiskOutboxEventService {

    /** 按Outbox记录ID查询 */
    RiskOutboxEventVo queryById(Long outboxId);

    /** 分页查询Outbox事件 */
    PageResult<RiskOutboxEventVo> queryPageList(RiskOutboxEventBo bo, PageQuery pageQuery);

    /** 查询Outbox事件列表 */
    List<RiskOutboxEventVo> queryList(RiskOutboxEventBo bo);

    /** 新增Outbox事件 */
    Boolean insertByBo(RiskOutboxEventBo bo);

    /** 修改Outbox事件 */
    Boolean updateByBo(RiskOutboxEventBo bo);

    /** 批量删除Outbox事件 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
