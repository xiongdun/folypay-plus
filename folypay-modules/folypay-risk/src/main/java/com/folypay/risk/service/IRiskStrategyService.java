package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskStrategyBo;
import com.folypay.risk.domain.vo.RiskStrategyVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险策略主档服务。
 */
public interface IRiskStrategyService {

    /** 按策略ID查询 */
    RiskStrategyVo queryById(Long strategyId);

    /** 分页查询策略 */
    PageResult<RiskStrategyVo> queryPageList(RiskStrategyBo bo, PageQuery pageQuery);

    /** 查询策略列表 */
    List<RiskStrategyVo> queryList(RiskStrategyBo bo);

    /** 新增策略主档 */
    Boolean insertByBo(RiskStrategyBo bo);

    /** 修改主档非运行指针信息 */
    Boolean updateByBo(RiskStrategyBo bo);

    /** 无历史版本的策略才允许删除 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
