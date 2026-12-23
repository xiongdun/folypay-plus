package com.folypay.mall.store.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.store.domain.StoreEmployeeStore;
import com.folypay.mall.store.domain.StoreEmployee;
import com.folypay.mall.store.mapper.StoreEmployeeMapper;
import com.folypay.mall.store.mapper.StoreEmployeeStoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Set;

/** 每个门店请求都重新校验会话、员工映射和门店启用状态。 */
@Service
@RequiredArgsConstructor
public class StoreAccessService {
    private final StoreSessionProvider sessionProvider;
    private final StoreEmployeeStoreMapper employeeStoreMapper;
    private final StoreEmployeeMapper employeeMapper;
    private final MallStoreMapper storeMapper;

    public StoreSession require(String permission) {
        StoreSession session = sessionProvider.current();
        StoreEmployee employee = employeeMapper.selectById(session.employeeId());
        StoreEmployeeStore mapping = employeeStoreMapper.selectOne(QueryBuilder.lambda(StoreEmployeeStore.class)
            .eq(true, StoreEmployeeStore::getEmployeeId, session.employeeId())
            .eq(true, StoreEmployeeStore::getStoreId, session.storeId()).build());
        MallStore store = storeMapper.selectById(session.storeId());
        if (employee == null || !EnableStatusEnum.ENABLE.getCode().equals(employee.getStatus())
            || mapping == null || !EnableStatusEnum.ENABLE.getCode().equals(mapping.getStatus())
            || store == null || !EnableStatusEnum.ENABLE.getCode().equals(store.getStatus())) {
            throw new ServiceException("门店已停用或员工访问权限已撤销");
        }
        Set<String> granted = StringUtils.isBlank(mapping.getPermissions()) ? Set.of() : java.util.Arrays.stream(
            mapping.getPermissions().split(",")).map(String::trim).collect(java.util.stream.Collectors.toSet());
        if (StringUtils.isNotBlank(permission) && !granted.contains(permission)
            && !granted.contains("store:*")) {
            throw new ServiceException("当前员工无该门店操作权限");
        }
        return session;
    }
}
