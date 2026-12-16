package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskDecisionFeatureBo;
import com.folypay.risk.domain.vo.RiskDecisionFeatureVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险决策变量快照服务。
 */
public interface IRiskDecisionFeatureService {

    /** 按变量快照ID查询 */
    RiskDecisionFeatureVo queryById(Long featureId);

    /** 分页查询变量快照 */
    PageResult<RiskDecisionFeatureVo> queryPageList(RiskDecisionFeatureBo bo, PageQuery pageQuery);

    /** 查询变量快照列表 */
    List<RiskDecisionFeatureVo> queryList(RiskDecisionFeatureBo bo);

    /** 新增变量快照 */
    Boolean insertByBo(RiskDecisionFeatureBo bo);

    /** 修改变量快照 */
    Boolean updateByBo(RiskDecisionFeatureBo bo);

    /** 批量删除变量快照 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
