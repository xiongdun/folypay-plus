package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.domain.bo.CreditCustomerBo;
import com.folypay.credit.domain.vo.CreditCustomerVo;

import java.util.List;

/**
 * 信贷客户 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface ICreditCustomerService {

    /**
     * 分页查询客户列表
     */
    PageResult<CreditCustomerVo> selectPageCustomerList(CreditCustomerBo bo, PageQuery pageQuery);

    /**
     * 根据客户ID查询客户信息
     */
    CreditCustomerVo selectCustomerById(Long customerId);

    /**
     * 查询客户列表
     */
    List<CreditCustomerVo> selectCustomerList(CreditCustomerBo bo);

    /**
     * 客户进件(CURP唯一 + CLABE校验, 初始为待认证/潜在客户)
     */
    void insertCustomer(CreditCustomerBo bo);

    /**
     * 修改客户
     */
    void updateCustomer(CreditCustomerBo bo);

    /**
     * 批量删除客户
     */
    void deleteCustomerByIds(List<Long> customerIds);

    /**
     * 校验CURP是否唯一
     *
     * @return true唯一 false已存在
     */
    boolean checkCurpUnique(CreditCustomerBo bo);

    /**
     * KYC认证通过(客户转为正常)
     */
    void kycSuccess(Long customerId);

    /**
     * KYC认证失败(客户保持潜在, 可重新认证)
     */
    void kycFail(Long customerId);

}
