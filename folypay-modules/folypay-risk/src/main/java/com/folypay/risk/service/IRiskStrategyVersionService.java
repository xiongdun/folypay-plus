package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyRegressionReport;
import com.folypay.risk.core.strategy.StrategyRegressionSample;
import com.folypay.risk.domain.bo.RiskStrategyVersionBo;
import com.folypay.risk.domain.vo.RiskStrategyVersionVo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 风险策略版本与发布门禁服务。
 */
public interface IRiskStrategyVersionService {

    /** 按版本ID查询 */
    RiskStrategyVersionVo queryById(Long strategyVersionId);

    /** 分页查询版本 */
    PageResult<RiskStrategyVersionVo> queryPageList(RiskStrategyVersionBo bo, PageQuery pageQuery);

    /** 查询版本列表 */
    List<RiskStrategyVersionVo> queryList(RiskStrategyVersionBo bo);

    /** 查询策略全部历史版本 */
    List<RiskStrategyVersionVo> queryByStrategyId(Long strategyId);

    /** 创建独立草稿版本 */
    RiskStrategyVersionVo createNewVersion(RiskStrategyVersionBo bo);

    /** 创建独立草稿版本 */
    Boolean insertByBo(RiskStrategyVersionBo bo);

    /** 修改草稿并使既有校验、回归和审批失效 */
    Boolean updateByBo(RiskStrategyVersionBo bo);

    /** 从历史版本复制新草稿，原版本保持不变 */
    RiskStrategyVersionVo copyForEdit(Long sourceVersionId, String changeSummary);

    /** 执行静态编译和依赖检查 */
    RiskStrategyVersionVo validateVersion(Long strategyVersionId);

    /** 执行历史样本回归并保存逐项差异 */
    StrategyRegressionReport runRegression(Long strategyVersionId, List<StrategyRegressionSample> samples,
                                           BigDecimal allowedDifferenceRate);

    /** 全部门禁通过后批准版本 */
    RiskStrategyVersionVo approve(Long strategyVersionId, String approver, String opinion);

    /** 发布或回滚前重新核验版本、制品和依赖门禁 */
    void assertPublishable(Long strategyVersionId, boolean rollback);

    /** 发布生效时冻结版本，内容不可再修改 */
    void markPublished(Long strategyVersionId, LocalDateTime publishedTime);

    /** 加载并校验不可变编译版本 */
    CompiledStrategy getCompiledStrategy(Long strategyVersionId);

    /** 历史策略版本禁止删除 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
