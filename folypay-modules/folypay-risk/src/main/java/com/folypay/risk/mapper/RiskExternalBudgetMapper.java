package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskExternalBudget;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 外部数据预算配额数据层。
 */
public interface RiskExternalBudgetMapper extends BaseMapperPlus<RiskExternalBudget, RiskExternalBudget> {

    /** 按数据源、产品与场景选择最具体的预算记录。 */
    @Select("select * from risk_external_budget where del_flag = '0' and datasource_code = #{datasourceCode} "
        + "and period_type = #{periodType} and budget_date = #{budgetDate} "
        + "and (scene_code = #{sceneCode} or scene_code = '') and (product_id = #{productId} or product_id = 0) "
        + "order by case when scene_code = #{sceneCode} then 0 else 1 end, "
        + "case when product_id = #{productId} then 0 else 1 end limit 1")
    RiskExternalBudget selectEffective(@Param("datasourceCode") String datasourceCode,
                                       @Param("periodType") String periodType,
                                       @Param("budgetDate") LocalDate budgetDate,
                                       @Param("sceneCode") String sceneCode,
                                       @Param("productId") Long productId);

    /** 原子占用一次调用配额与成本，达到配额上限时标记超限。 */
    @Update("update risk_external_budget set used_count = used_count + 1, "
        + "cost_amount = cost_amount + #{feeAmount}, "
        + "budget_status = case "
        + "when (quota_limit > 0 and used_count + 1 >= quota_limit) "
        + "or (cost_limit > 0 and cost_amount + #{feeAmount} >= cost_limit) then 'EXCEEDED' "
        + "when (quota_limit > 0 and (used_count + 1) * 1.0 / quota_limit >= alert_threshold) "
        + "or (cost_limit > 0 and (cost_amount + #{feeAmount}) * 1.0 / cost_limit >= alert_threshold) "
        + "then 'THROTTLED' else 'ACTIVE' end, update_time = #{now} "
        + "where budget_id = #{budgetId} and del_flag = '0' and budget_status <> 'EXCEEDED' "
        + "and (quota_limit = 0 or used_count < quota_limit) "
        + "and (cost_limit = 0 or cost_amount + #{feeAmount} <= cost_limit)")
    int tryConsume(@Param("budgetId") Long budgetId, @Param("feeAmount") BigDecimal feeAmount,
                   @Param("now") LocalDateTime now);

    /** 未实际发起供应商调用时释放已占用的配额。 */
    @Update("update risk_external_budget set "
        + "used_count = case when used_count > 0 then used_count - 1 else 0 end, "
        + "cost_amount = case when cost_amount >= #{feeAmount} then cost_amount - #{feeAmount} else 0 end, "
        + "budget_status = case "
        + "when (quota_limit > 0 and used_count >= quota_limit) "
        + "or (cost_limit > 0 and cost_amount >= cost_limit) then 'EXCEEDED' "
        + "when (quota_limit > 0 and used_count * 1.0 / quota_limit >= alert_threshold) "
        + "or (cost_limit > 0 and cost_amount * 1.0 / cost_limit >= alert_threshold) "
        + "then 'THROTTLED' else 'ACTIVE' end, update_time = #{now} "
        + "where budget_id = #{budgetId} and del_flag = '0'")
    int release(@Param("budgetId") Long budgetId, @Param("feeAmount") BigDecimal feeAmount,
                @Param("now") LocalDateTime now);
}
