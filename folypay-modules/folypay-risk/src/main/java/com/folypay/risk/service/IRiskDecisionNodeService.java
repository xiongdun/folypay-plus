package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskDecisionNodeBo;
import com.folypay.risk.domain.vo.RiskDecisionNodeVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险决策节点证据服务。
 */
public interface IRiskDecisionNodeService {

    /** 按决策节点记录ID查询 */
    RiskDecisionNodeVo queryById(Long nodeRecordId);

    /** 分页查询决策节点证据 */
    PageResult<RiskDecisionNodeVo> queryPageList(RiskDecisionNodeBo bo, PageQuery pageQuery);

    /** 查询决策节点证据列表 */
    List<RiskDecisionNodeVo> queryList(RiskDecisionNodeBo bo);

    /** 新增决策节点证据 */
    Boolean insertByBo(RiskDecisionNodeBo bo);

    /** 修改决策节点证据 */
    Boolean updateByBo(RiskDecisionNodeBo bo);

    /** 批量删除决策节点证据 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
