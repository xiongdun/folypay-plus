package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditCancelBo;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.vo.CreditApplyVo;

import java.util.List;

/**
 * 授信申请 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface ICreditApplyService {

    /**
     * 分页查询授信申请列表
     */
    PageResult<CreditApplyVo> selectPageApplyList(CreditApplyBo bo, PageQuery pageQuery);

    /**
     * 根据申请ID查询授信申请
     */
    CreditApplyVo selectApplyById(Long applyId);

    /**
     * 新增授信申请(默认申请中/待审批)
     */
    void insertApply(CreditApplyBo bo);

    /**
     * 修改授信申请
     */
    void updateApply(CreditApplyBo bo);

    /**
     * 批量删除授信申请
     */
    void deleteApplyByIds(List<Long> applyIds);

    /**
     * 授信审批通过: 更新申请为已生效, 生成授信合同并开立额度账户
     */
    void approve(CreditApplyBo bo);

    /**
     * 授信审批拒绝: 流程处理成功, 业务状态为已拒绝
     */
    void reject(CreditApplyBo bo);

    /**
     * 按商城订单号和取消请求号幂等取消分期授信，已有额度或借据占用时拒绝普通关闭。
     *
     * @param request 取消请求
     * @return 首次取消事实；申请不存在时返回无需处理的成功结果
     */
    RemoteCreditActionVo cancelInstallmentCredit(RemoteCreditCancelBo request);

    /**
     * 幂等回写风险处理状态和业务结果，仅最终通过且产品允许自动生效时生成合同及额度。
     *
     * @param applyId 授信申请ID
     * @param result 风险当前状态或最终结果
     */
    void applyRiskResult(Long applyId, RiskResult result);

}
