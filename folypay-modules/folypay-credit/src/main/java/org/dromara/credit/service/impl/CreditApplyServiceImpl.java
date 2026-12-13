package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.credit.domain.CreditApply;
import org.dromara.credit.domain.CreditContract;
import org.dromara.credit.domain.CreditLine;
import org.dromara.credit.domain.CreditProduct;
import org.dromara.credit.domain.bo.CreditApplyBo;
import org.dromara.credit.domain.vo.CreditApplyVo;
import org.dromara.credit.enums.CreditContractStatusEnum;
import org.dromara.credit.enums.CreditLineStatusEnum;
import org.dromara.credit.enums.GrantBizStatusEnum;
import org.dromara.credit.enums.ProcessStatusEnum;
import org.dromara.credit.mapper.CreditApplyMapper;
import org.dromara.credit.mapper.CreditContractMapper;
import org.dromara.credit.mapper.CreditLineMapper;
import org.dromara.credit.mapper.CreditProductMapper;
import org.dromara.credit.service.ICreditApplyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 授信申请 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class CreditApplyServiceImpl extends ServiceImpl<CreditApplyMapper, CreditApply> implements ICreditApplyService {

    private final CreditApplyMapper applyMapper;
    private final CreditContractMapper contractMapper;
    private final CreditLineMapper lineMapper;
    private final CreditProductMapper productMapper;

    /**
     * select page apply list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<CreditApplyVo> selectPageApplyList(CreditApplyBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<CreditApply> lqw = buildQueryWrapper(bo);
        Page<CreditApplyVo> page = applyMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * select apply by id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public CreditApplyVo selectApplyById(Long applyId) {
        return applyMapper.selectVoById(applyId);
    }

    private LambdaQueryWrapper<CreditApply> buildQueryWrapper(CreditApplyBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(CreditApply.class)
            .eqIfText(CreditApply::getApplyNo, bo.getApplyNo())
            .eqIfPresent(CreditApply::getCustomerId, bo.getCustomerId())
            .eqIfPresent(CreditApply::getProductId, bo.getProductId())
            .eqIfText(CreditApply::getProcessStatus, bo.getProcessStatus())
            .eqIfText(CreditApply::getBizStatus, bo.getBizStatus())
            .betweenParams(CreditApply::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(CreditApply::getApplyId)
            .build();
    }

    /**
     * insert apply
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void insertApply(CreditApplyBo bo) {
        CreditApply apply = MapstructUtils.convert(bo, CreditApply.class);
        apply.setApplyNo("CA" + IdWorker.getId());
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        applyMapper.insert(apply);
    }

    /**
     * update apply
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void updateApply(CreditApplyBo bo) {
        CreditApply apply = MapstructUtils.convert(bo, CreditApply.class);
        applyMapper.updateById(apply);
    }

    /**
     * delete apply by ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void deleteApplyByIds(List<Long> applyIds) {
        applyMapper.deleteByIds(applyIds);
    }

    /**
     * approve
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(CreditApplyBo bo) {
        CreditApply apply = applyMapper.selectById(bo.getApplyId());
        if (apply == null) {
            throw new ServiceException("授信申请不存在");
        }
        if (StringUtils.notEquals(GrantBizStatusEnum.APPLYING.getCode(), apply.getBizStatus())) {
            throw new ServiceException("当前申请状态不允许审批,状态:" + apply.getBizStatus());
        }
        BigDecimal approveAmount = bo.getApproveAmount() != null ? bo.getApproveAmount() : apply.getApplyAmount();
        // 1. 更新申请: 流程成功 + 业务生效
        apply.setApproveAmount(approveAmount);
        apply.setApproveTerm(bo.getApproveTerm() != null ? bo.getApproveTerm() : apply.getApplyTerm());
        apply.setApprover(bo.getApprover());
        apply.setApproveOpinion(bo.getApproveOpinion());
        apply.setApproveTime(LocalDateTime.now());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus(GrantBizStatusEnum.EFFECTIVE.getCode());
        applyMapper.updateById(apply);

        // 2. 生成授信合同
        CreditProduct product = productMapper.selectById(apply.getProductId());
        CreditContract contract = new CreditContract();
        contract.setContractNo("CC" + IdWorker.getId());
        contract.setApplyId(apply.getApplyId());
        contract.setCustomerId(apply.getCustomerId());
        contract.setProductId(apply.getProductId());
        contract.setContractAmount(approveAmount);
        contract.setCurrency(apply.getCurrency());
        if (product != null) {
            contract.setInterestRate(product.getInterestRate());
            contract.setCatRate(product.getCatRate());
        }
        contract.setSignDate(LocalDateTime.now());
        contract.setEffectiveDate(LocalDateTime.now());
        contract.setExpireDate(apply.getExpireDate());
        contract.setProcessStatus("SIGNED");
        contract.setBizStatus(CreditContractStatusEnum.EFFECTIVE.getCode());
        contractMapper.insert(contract);

        // 3. 开立额度账户(循环额度)
        CreditLine line = new CreditLine();
        line.setCreditContractId(contract.getContractId());
        line.setCustomerId(apply.getCustomerId());
        line.setProductId(apply.getProductId());
        line.setTotalAmount(approveAmount);
        line.setUsedAmount(BigDecimal.ZERO);
        line.setAvailableAmount(approveAmount);
        line.setFrozenAmount(BigDecimal.ZERO);
        line.setCurrency(apply.getCurrency());
        line.setEffectiveDate(LocalDateTime.now());
        line.setExpireDate(apply.getExpireDate());
        line.setBizStatus(CreditLineStatusEnum.NORMAL.getCode());
        lineMapper.insert(line);
    }

    /**
     * reject
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(CreditApplyBo bo) {
        CreditApply apply = applyMapper.selectById(bo.getApplyId());
        if (apply == null) {
            throw new ServiceException("授信申请不存在");
        }
        if (StringUtils.notEquals(GrantBizStatusEnum.APPLYING.getCode(), apply.getBizStatus())) {
            throw new ServiceException("当前申请状态不允许审批,状态:" + apply.getBizStatus());
        }
        apply.setApprover(bo.getApprover());
        apply.setApproveOpinion(bo.getApproveOpinion());
        apply.setApproveTime(LocalDateTime.now());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus(GrantBizStatusEnum.REJECTED.getCode());
        applyMapper.updateById(apply);
    }

}
