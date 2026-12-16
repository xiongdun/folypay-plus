package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskVariableBo;
import com.folypay.risk.domain.vo.RiskVariableVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险变量定义服务。
 */
public interface IRiskVariableService {

    /** 按变量ID查询 */
    RiskVariableVo queryById(Long variableId);

    /** 分页查询变量 */
    PageResult<RiskVariableVo> queryPageList(RiskVariableBo bo, PageQuery pageQuery);

    /** 查询变量列表 */
    List<RiskVariableVo> queryList(RiskVariableBo bo);

    /** 登记永久唯一变量编码 */
    Boolean insertByBo(RiskVariableBo bo);

    /** 修改变量定义，禁止改变变量编码 */
    Boolean updateByBo(RiskVariableBo bo);

    /** 禁止删除变量，避免编码复用 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
