package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskListInstitutionDim;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 名单机构维表数据层。
 */
public interface RiskListInstitutionDimMapper extends BaseMapperPlus<RiskListInstitutionDim, RiskListInstitutionDim> {

    /**
     * 查询当前有效版本。
     */
    @Select("select * from risk_list_institution_dim where del_flag = '0' and institution_code = #{code} "
        + "order by version_no desc limit 1")
    RiskListInstitutionDim selectByCode(String code);

    /**
     * 查询包含历史归档版本的完整版本链。
     */
    @Select("select * from risk_list_institution_dim where del_flag = '0' and (institution_code = #{code} "
        + "or institution_code like concat(#{code}, '#HIST#%')) order by version_no desc")
    List<RiskListInstitutionDim> selectHistory(String code);
}
