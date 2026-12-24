package com.folypay.mall.service;

import com.folypay.mall.domain.bo.StoreEmployeeBo;
import com.folypay.mall.domain.vo.StoreEmployeeVo;

import java.util.List;

/** 后台门店员工维护。 */
public interface IStoreEmployeeAdminService {
    List<StoreEmployeeVo> list(String username, String employeeName, String status, Long storeId);

    StoreEmployeeVo detail(Long employeeId);

    Boolean create(StoreEmployeeBo bo);

    Boolean update(StoreEmployeeBo bo);

    Boolean disable(Long employeeId);
}
