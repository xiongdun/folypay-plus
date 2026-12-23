package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.bo.CreditCustomerBo;
import com.folypay.credit.domain.vo.CreditCustomerVo;
import com.folypay.credit.enums.CustomerBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.service.ICreditCustomerService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 信贷客户 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class CreditCustomerServiceImpl extends ServiceImpl<CreditCustomerMapper, CreditCustomer> implements ICreditCustomerService {

    private final CreditCustomerMapper customerMapper;

    /**
     * select page customer list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<CreditCustomerVo> selectPageCustomerList(CreditCustomerBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<CreditCustomer> lqw = buildQueryWrapper(bo);
        Page<CreditCustomerVo> page = customerMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * select customer by id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public CreditCustomerVo selectCustomerById(Long customerId) {
        return customerMapper.selectVoById(customerId);
    }

    /**
     * select customer list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<CreditCustomerVo> selectCustomerList(CreditCustomerBo bo) {
        return customerMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<CreditCustomer> buildQueryWrapper(CreditCustomerBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(CreditCustomer.class)
            .likeIfText(CreditCustomer::getCustomerName, bo.getCustomerName())
            .eqIfText(CreditCustomer::getCurp, bo.getCurp())
            .eqIfText(CreditCustomer::getMobile, bo.getMobile())
            .eqIfText(CreditCustomer::getBizStatus, bo.getBizStatus())
            .eqIfText(CreditCustomer::getRegisterChannel, bo.getRegisterChannel())
            .betweenParams(CreditCustomer::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(CreditCustomer::getCustomerId)
            .build();
    }

    /**
     * insert customer
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void insertCustomer(CreditCustomerBo bo) {
        if (!checkCurpUnique(bo)) {
            throw new ServiceException("客户进件失败,CURP已存在");
        }
        validateClabe(bo.getClabe());
        CreditCustomer customer = MapstructUtils.convert(bo, CreditCustomer.class);
        customer.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        customer.setBizStatus(CustomerBizStatusEnum.POTENTIAL.getCode());
        customerMapper.insert(customer);
    }

    /**
     * update customer
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void updateCustomer(CreditCustomerBo bo) {
        CreditCustomer existing = bo.getId() == null ? null : customerMapper.selectById(bo.getId());
        if (existing == null) {
            throw new ServiceException("客户档案不存在");
        }
        if (!checkCurpUnique(bo)) {
            throw new ServiceException("修改客户失败,CURP已存在");
        }
        validateClabe(bo.getClabe());
        CreditCustomer customer = MapstructUtils.convert(bo, CreditCustomer.class);
        // 客户流程/业务状态只能走 KYC 与进件领域动作，通用编辑不得越过状态机。
        customer.setProcessStatus(existing.getProcessStatus());
        customer.setBizStatus(existing.getBizStatus());
        customer.setKycCompletedTime(existing.getKycCompletedTime());
        customerMapper.updateById(customer);
    }

    /**
     * delete customer by ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void deleteCustomerByIds(List<Long> customerIds) {
        customerMapper.deleteByIds(customerIds);
    }

    /**
     * check curp unique
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean checkCurpUnique(CreditCustomerBo bo) {
        boolean exist = customerMapper.lambda()
            .eq(CreditCustomer::getCurp, bo.getCurp())
            .neIfPresent(CreditCustomer::getId, bo.getId())
            .exists();
        return !exist;
    }

    /**
     * kyc success
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void kycSuccess(Long id) {
        CreditCustomer customer = new CreditCustomer();
        customer.setId(id);
        customer.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        customer.setBizStatus(CustomerBizStatusEnum.NORMAL.getCode());
        customerMapper.updateById(customer);
    }

    /**
     * kyc fail
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void kycFail(Long id) {
        CreditCustomer customer = new CreditCustomer();
        customer.setId(id);
        customer.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        customerMapper.updateById(customer);
    }

    /**
     * 校验CLABE银行标准账号, 非空时须为18位数字
     */
    private void validateClabe(String clabe) {
        if (StringUtils.isNotBlank(clabe) && !clabe.matches("\\d{18}")) {
            throw new ServiceException("CLABE银行账号格式错误,须为18位数字");
        }
    }

}
