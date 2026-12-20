package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.domain.bo.LoanApplyBo;
import com.folypay.credit.domain.vo.LoanApplyVo;

import java.util.List;

/**
 * 用信申请 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface ILoanApplyService {

    /**
     * 分页查询用信申请列表
     */
    PageResult<LoanApplyVo> selectPageApplyList(LoanApplyBo bo, PageQuery pageQuery);

    /**
     * 根据申请ID查询用信申请
     */
    LoanApplyVo selectApplyById(Long loanApplyId);

    /**
     * 新增用信申请(默认申请中/待审批)
     */
    void insertApply(LoanApplyBo bo);

    /**
     * 修改用信申请
     */
    void updateApply(LoanApplyBo bo);

    /**
     * 批量删除用信申请
     */
    void deleteApplyByIds(List<Long> loanApplyIds);

    /**
     * 用信审批通过(业务状态转为待放款)
     */
    void approve(LoanApplyBo bo);

    /**
     * 放款: 占用额度 + 生成借据与还款计划 + 更新申请为已放款
     */
    void disburse(Long loanApplyId);

    /**
     * 幂等回写用信风险状态；商城申请最终通过后继续幂等放款。
     *
     * @param loanApplyId 用信申请ID
     * @param result 风险当前状态或最终结果
     */
    void applyRiskResult(Long loanApplyId, RiskResult result);

    /**
     * 商城分期用信受理: 按商城订单号与用信请求号幂等创建申请，最终通过后完成放款。
     *
     * @param request 用信请求(授信合同号/商城订单号/用信请求号/用信金额/期数)
     * @return 当前用信状态及最终借据编号
     */
    RemoteLoanApplyVo applyLoan(RemoteLoanApplyBo request);

    /**
     * 按商城订单号和用信请求号只读查询用信事实。
     *
     * @param mallOrderNo 商城订单编号
     * @param loanRequestId 用信请求编号
     * @return 当前用信状态；不存在时返回 NOT_FOUND
     */
    RemoteLoanApplyVo getLoanApply(String mallOrderNo, String loanRequestId);

}
