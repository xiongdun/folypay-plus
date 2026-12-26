package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.core.strategy.ExperimentEvaluationResult;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.domain.bo.RiskExperimentBo;
import com.folypay.risk.domain.bo.RiskExperimentEvaluationBo;
import com.folypay.risk.domain.vo.RiskExperimentVo;

import java.util.List;

/**
 * 风险策略冠军挑战者实验服务。
 */
public interface IRiskExperimentService {

    /** 按实验ID查询 */
    RiskExperimentVo queryById(Long experimentId);

    /** 分页查询实验 */
    PageResult<RiskExperimentVo> queryPageList(RiskExperimentBo bo, PageQuery pageQuery);

    /** 查询实验列表 */
    List<RiskExperimentVo> queryList(RiskExperimentBo bo);

    /** 创建实验草稿 */
    RiskExperimentVo createExperiment(RiskExperimentBo bo);

    /** 修改实验草稿 */
    RiskExperimentVo updateExperiment(RiskExperimentBo bo);

    /** 启动或按计划启动实验 */
    RiskExperimentVo start(Long experimentId);

    /** 暂停实验流量 */
    RiskExperimentVo pause(Long experimentId);

    /** 记录成熟样本评价，不自动晋级 */
    ExperimentEvaluationResult recordEvaluation(Long experimentId, RiskExperimentEvaluationBo bo);

    /** 满足全部门禁后生成晋级申请 */
    RiskExperimentVo requestPromotion(Long experimentId);

    /** 授权审批后通过新发布替换冠军 */
    RiskExperimentVo approvePromotion(Long experimentId, String approver, String opinion);

    /** 拒绝晋级申请 */
    RiskExperimentVo rejectPromotion(Long experimentId, String approver, String opinion);

    /** 按实验范围、时点和稳定哈希判断是否进入挑战者流量 */
    boolean isChallenger(Long experimentId, StrategyRouteContext context);

    /** 终止实验，后续新请求全部回到冠军且保留历史记录 */
    RiskExperimentVo terminate(Long experimentId, String operator, String reason);
}
