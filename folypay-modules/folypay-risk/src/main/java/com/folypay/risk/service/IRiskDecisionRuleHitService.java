package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskDecisionRuleHitBo;
import com.folypay.risk.domain.vo.RiskDecisionRuleHitVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险规则命中证据服务。
 */
public interface IRiskDecisionRuleHitService {

    /** 按规则命中记录ID查询 */
    RiskDecisionRuleHitVo queryById(Long ruleHitId);

    /** 分页查询规则命中证据 */
    PageResult<RiskDecisionRuleHitVo> queryPageList(RiskDecisionRuleHitBo bo, PageQuery pageQuery);

    /** 查询规则命中证据列表 */
    List<RiskDecisionRuleHitVo> queryList(RiskDecisionRuleHitBo bo);

    /** 新增规则命中证据 */
    Boolean insertByBo(RiskDecisionRuleHitBo bo);

    /** 修改规则命中证据 */
    Boolean updateByBo(RiskDecisionRuleHitBo bo);

    /** 批量删除规则命中证据 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
