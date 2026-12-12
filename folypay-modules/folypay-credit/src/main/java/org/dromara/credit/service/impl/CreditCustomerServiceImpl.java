package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.credit.domain.CreditCustomer;
import org.dromara.credit.domain.bo.CreditCustomerBo;
import org.dromara.credit.domain.vo.CreditCustomerVo;
import org.dromara.credit.enums.CustomerBizStatusEnum;
import org.dromara.credit.enums.ProcessStatusEnum;
import org.dromara.credit.mapper.CreditCustomerMapper;
import org.dromara.credit.service.ICreditCustomerService;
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
        if (!checkCurpUnique(bo)) {
            throw new ServiceException("修改客户失败,CURP已存在");
        }
        validateClabe(bo.getClabe());
        CreditCustomer customer = MapstructUtils.convert(bo, CreditCustomer.class);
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
            .neIfPresent(CreditCustomer::getCustomerId, bo.getCustomerId())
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
    public void kycSuccess(Long customerId) {
        CreditCustomer customer = new CreditCustomer();
        customer.setCustomerId(customerId);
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
    public void kycFail(Long customerId) {
        CreditCustomer customer = new CreditCustomer();
        customer.setCustomerId(customerId);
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
