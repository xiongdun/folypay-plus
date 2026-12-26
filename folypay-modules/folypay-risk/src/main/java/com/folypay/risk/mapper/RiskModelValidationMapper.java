package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.vo.RiskModelValidationVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 风险模型验证记录数据层。 */
public interface RiskModelValidationMapper extends BaseMapperPlus<RiskModelValidation, RiskModelValidationVo> {

    /** 按验证记录编号查询 */
    default RiskModelValidation selectByNo(String validationNo) {
        return selectOne(QueryBuilder.lambda(RiskModelValidation.class)
            .eq(RiskModelValidation::getValidationNo, validationNo)
            .build());
    }

    @Select("select * from risk_model_validation where model_version_id = #{modelVersionId} "
        + "and validation_type = 'FAIRNESS' and del_flag = '0' order by validation_id desc")
    List<RiskModelValidation> selectFairnessByVersionId(@Param("modelVersionId") Long modelVersionId);
}
