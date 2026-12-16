package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskDecisionModelBo;
import com.folypay.risk.domain.vo.RiskDecisionModelVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险决策模型调用证据服务。
 */
public interface IRiskDecisionModelService {

    /** 按模型调用记录ID查询 */
    RiskDecisionModelVo queryById(Long decisionModelId);

    /** 分页查询模型调用证据 */
    PageResult<RiskDecisionModelVo> queryPageList(RiskDecisionModelBo bo, PageQuery pageQuery);

    /** 查询模型调用证据列表 */
    List<RiskDecisionModelVo> queryList(RiskDecisionModelBo bo);

    /** 新增模型调用证据 */
    Boolean insertByBo(RiskDecisionModelBo bo);

    /** 修改模型调用证据 */
    Boolean updateByBo(RiskDecisionModelBo bo);

    /** 批量删除模型调用证据 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
