package com.folypay.credit.service;

import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.domain.CustomerInfo;

/**
 * 自然人客户主档 服务层(稳定, 证件号码唯一, 跨申请复用)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface ICustomerInfoService {

    /**
     * 按证件号码复用或建档自然人主档
     *
     * @param basic 进件客户基本信息
     * @return 复用或新建的自然人主档(含customerId)
     */
    CustomerInfo reuseOrCreate(CustomerBasicInfo basic);

    /**
     * 按证件号码查询自然人主档
     *
     * @param documentNumber 证件号码
     * @return 自然人主档, 不存在返回null
     */
    CustomerInfo getByDocumentNumber(String documentNumber);

}
