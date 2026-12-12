package org.dromara.credit.service;

import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.credit.domain.bo.LoanApplyBo;
import org.dromara.credit.domain.vo.LoanApplyVo;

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

}
