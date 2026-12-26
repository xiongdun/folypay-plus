package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.bo.RiskDecisionBo;
import com.folypay.risk.domain.vo.RiskDecisionVo;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 风险决策服务。
 */
public interface IRiskDecisionService {

    /** 按决策ID查询 */
    RiskDecisionVo queryById(Long decisionId);

    /** 分页查询风险决策 */
    PageResult<RiskDecisionVo> queryPageList(RiskDecisionBo bo, PageQuery pageQuery);

    /** 查询风险决策列表 */
    List<RiskDecisionVo> queryList(RiskDecisionBo bo);

    /** 新增风险决策 */
    Boolean insertByBo(RiskDecisionBo bo);

    /** 修改风险决策 */
    Boolean updateByBo(RiskDecisionBo bo);

    /** 批量删除风险决策 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);

    /** 按场景和请求流水号查询决策实体 */
    RiskDecision queryByRequest(String sceneCode, String requestId);

    /** 按决策ID查询实体 */
    RiskDecision queryEntityById(Long decisionId);

    /** 查询直接关联到原决策的最新重评决策。 */
    RiskDecision queryLatestByOriginalDecisionId(Long originalDecisionId);

    /** 插入唯一决策主体 */
    Boolean insertDecision(RiskDecision decision);

    /**
     * 原子开始一次技术尝试，处理中仅允许超时恢复。
     *
     * @return true 表示当前调用获得执行权
     */
    Boolean startAttempt(Long decisionId, LocalDateTime startTime, LocalDateTime recoverableBefore);

    /** 以当前尝试号原子保存本次业务结果 */
    Boolean completeAttempt(RiskDecision decision);

    /**
     * 将待人工复审决策切换到同一 attempt 的处理中状态。
     *
     * @return true 表示当前复审获得最终结论写入权
     */
    Boolean startManualReview(Long decisionId, Integer attemptNo);

    /** 将同一非最终人工或补件决策原子切换到补件等待状态。 */
    Boolean requestSupplement(Long decisionId, Integer attemptNo);

    /** 将当前技术尝试标记为可恢复失败 */
    Boolean failAttempt(Long decisionId, Integer attemptNo, String errorCode, String errorMessage, Long costTime);
}
