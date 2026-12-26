package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskListProductDim;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 名单产品维表数据层。
 */
public interface RiskListProductDimMapper extends BaseMapperPlus<RiskListProductDim, RiskListProductDim> {

    /**
     * 查询当前有效版本。
     */
    @Select("select * from risk_list_product_dim where del_flag = '0' and product_code = #{code} "
        + "order by version_no desc limit 1")
    RiskListProductDim selectByCode(String code);

    /**
     * 查询包含历史归档版本的完整版本链。
     */
    @Select("select * from risk_list_product_dim where del_flag = '0' and (product_code = #{code} "
        + "or product_code like concat(#{code}, '#HIST#%')) order by version_no desc")
    List<RiskListProductDim> selectHistory(String code);
}
