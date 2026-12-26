package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.domain.bo.RepayApplyBo;
import com.folypay.credit.domain.vo.RepayApplyVo;

/**
 * 还款申请 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface IRepayApplyService {

    /**
     * 分页查询还款申请列表
     */
    PageResult<RepayApplyVo> selectPageApplyList(RepayApplyBo bo, PageQuery pageQuery);

    /**
     * 根据申请ID查询还款申请
     */
    RepayApplyVo selectApplyById(Long repayApplyId);

    /**
     * 新增还款申请(默认待扣款/待核销)
     */
    void insertApply(RepayApplyBo bo);

    /**
     * 扣款(已配置支付通道): 流程状态转为成功, 业务状态保持待核销
     */
    void deduct(Long repayApplyId);

    /**
     * 核销: 按计划冲抵 + 生成还款流水 + 恢复额度 + 结清 + 更新为已核销
     */
    void verify(Long repayApplyId);

    /**
     * 作废未形成有效扣款或成功支付交易的还款申请，不修改还款计划与额度。
     */
    void cancel(Long repayApplyId, String operator, String reason);

}
