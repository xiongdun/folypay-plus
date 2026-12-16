package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskModelValidationBo;
import com.folypay.risk.domain.vo.RiskModelValidationVo;

import java.util.Collection;
import java.util.List;

/** 风险模型独立验证记录服务。 */
public interface IRiskModelValidationService {
    /** 查询验证详情。 */ RiskModelValidationVo queryById(Long validationId);
    /** 分页查询验证。 */ PageResult<RiskModelValidationVo> queryPageList(RiskModelValidationBo bo, PageQuery pageQuery);
    /** 查询验证列表。 */ List<RiskModelValidationVo> queryList(RiskModelValidationBo bo);
    /** 查询版本验证历史。 */ List<RiskModelValidationVo> queryByVersionId(Long modelVersionId);
    /** 追加独立验证记录并固定开发人及独立性结论。 */ RiskModelValidationVo insertByBo(RiskModelValidationBo bo);
    /** 仅允许补充尚未完成的验证记录。 */ Boolean updateByBo(RiskModelValidationBo bo);
    /** 验证历史不允许删除。 */ Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
