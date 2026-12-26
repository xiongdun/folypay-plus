package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditProductRiskConfig;
import com.folypay.credit.domain.vo.CreditProductRiskConfigVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 信贷产品风险配置版本数据层。 */
public interface CreditProductRiskConfigMapper
    extends BaseMapperPlus<CreditProductRiskConfig, CreditProductRiskConfigVo> {

    @Select("select coalesce(max(version_no), 0) from credit_product_risk_config "
        + "where product_id = #{productId} and del_flag = '0'")
    Integer selectMaxVersion(@Param("productId") Long productId);

    @Select("select * from credit_product_risk_config where product_id = #{productId} "
        + "and del_flag = '0' order by version_no desc")
    List<CreditProductRiskConfig> selectByProductId(@Param("productId") Long productId);

    @Select("select * from credit_product_risk_config where product_id = #{productId} "
        + "and config_status = 'ACTIVE' and del_flag = '0' order by version_no desc limit 1")
    CreditProductRiskConfig selectActiveByProductId(@Param("productId") Long productId);
}
