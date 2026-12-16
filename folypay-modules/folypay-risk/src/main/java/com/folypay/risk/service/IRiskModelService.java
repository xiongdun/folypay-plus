package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskModelBo;
import com.folypay.risk.domain.vo.RiskModelVo;

import java.util.Collection;
import java.util.List;

/** 风险模型主档服务。 */
public interface IRiskModelService {
    /** 按ID查询模型。 */ RiskModelVo queryById(Long modelId);
    /** 分页查询模型。 */ PageResult<RiskModelVo> queryPageList(RiskModelBo bo, PageQuery pageQuery);
    /** 查询模型列表。 */ List<RiskModelVo> queryList(RiskModelBo bo);
    /** 登记模型主档。 */ RiskModelVo register(RiskModelBo bo);
    /** 修改非版本化主档信息。 */ Boolean updateByBo(RiskModelBo bo);
    /** 删除草稿主档；存在版本时禁止。 */ Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
