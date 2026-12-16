package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskVariableLineageBo;
import com.folypay.risk.domain.vo.RiskVariableImpactVo;
import com.folypay.risk.domain.vo.RiskVariableLineageVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险变量血缘服务。
 */
public interface IRiskVariableLineageService {

    /** 按血缘ID查询 */
    RiskVariableLineageVo queryById(Long lineageId);

    /** 分页查询血缘 */
    PageResult<RiskVariableLineageVo> queryPageList(RiskVariableLineageBo bo, PageQuery pageQuery);

    /** 查询血缘列表 */
    List<RiskVariableLineageVo> queryList(RiskVariableLineageBo bo);

    /** 新增血缘并阻止变量或模型循环依赖 */
    Boolean insertByBo(RiskVariableLineageBo bo);

    /** 历史血缘不可修改，应随新变量版本追加 */
    Boolean updateByBo(RiskVariableLineageBo bo);

    /** 历史血缘不可删除 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);

    /** 查询变量的传递下游影响对象和版本 */
    RiskVariableImpactVo queryDownstreamImpact(String variableCode);
}
