package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskVariableSetItemBo;
import com.folypay.risk.domain.vo.RiskVariableSetItemVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险变量集明细服务。
 */
public interface IRiskVariableSetItemService {

    /** 按明细ID查询 */
    RiskVariableSetItemVo queryById(Long itemId);

    /** 分页查询变量集明细 */
    PageResult<RiskVariableSetItemVo> queryPageList(RiskVariableSetItemBo bo, PageQuery pageQuery);

    /** 查询变量集明细列表 */
    List<RiskVariableSetItemVo> queryList(RiskVariableSetItemBo bo);

    /** 向草稿变量集添加固定变量版本 */
    Boolean insertByBo(RiskVariableSetItemBo bo);

    /** 修改草稿变量集明细 */
    Boolean updateByBo(RiskVariableSetItemBo bo);

    /** 从草稿变量集移除明细 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
