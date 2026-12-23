package com.folypay.mall.store.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.api.domain.store.RemoteStoreAccessVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.store.domain.StoreEmployeeStore;
import com.folypay.mall.store.domain.StoreEmployee;
import com.folypay.mall.store.mapper.StoreEmployeeMapper;
import com.folypay.mall.store.mapper.StoreEmployeeStoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** 按配置选择内部或 FOAL 员工适配，并统一门店访问语义。 */
@Service
@RequiredArgsConstructor
public class StoreEmployeeService {
    private final List<StoreChannelAdapter> adapters;
    private final StoreWorkbenchProperties properties;
    private final StoreEmployeeStoreMapper employeeStoreMapper;
    private final StoreEmployeeMapper employeeMapper;
    private final MallStoreMapper storeMapper;
    private final MallOrderMapper orderMapper;

    public RemoteStoreEmployeeAuthVo authenticate(RemoteStoreEmployeeLoginBo request) {
        StoreChannelAdapter adapter = adapters.stream()
            .filter(candidate -> candidate.channel().equalsIgnoreCase(properties.getEmployeeChannel()))
            .findFirst().orElseThrow(() -> new ServiceException("门店员工认证渠道未启用"));
        return adapter.authenticateEmployee(request);
    }

    public RemoteStoreAccessVo validateStoreAccess(Long employeeId, Long storeId) {
        RemoteStoreAccessVo result = new RemoteStoreAccessVo();
        result.setEmployeeId(employeeId);
        result.setStoreId(storeId);
        StoreEmployee employee = employeeId == null ? null : employeeMapper.selectById(employeeId);
        StoreEmployeeStore mapping = employeeStoreMapper.selectOne(QueryBuilder.lambda(StoreEmployeeStore.class)
            .eq(true, StoreEmployeeStore::getEmployeeId, employeeId)
            .eq(true, StoreEmployeeStore::getStoreId, storeId).build());
        MallStore store = storeMapper.selectById(storeId);
        boolean allowed = employee != null && EnableStatusEnum.ENABLE.getCode().equals(employee.getStatus())
            && mapping != null && EnableStatusEnum.ENABLE.getCode().equals(mapping.getStatus())
            && store != null && EnableStatusEnum.ENABLE.getCode().equals(store.getStatus());
        result.setAllowed(allowed);
        if (!allowed) {
            return result;
        }
        result.setEmployeeName(employee.getEmployeeName());
        result.setStoreName(StringUtils.blankToDefault(store.getNameEs(), store.getNameZh()));
        result.setPermissions(StringUtils.isBlank(mapping.getPermissions()) ? Set.of() : Arrays.stream(
            mapping.getPermissions().split(",")).map(String::trim).filter(StringUtils::isNotBlank)
            .collect(Collectors.toSet()));
        return result;
    }

    public boolean validateWorkbenchFileAccess(Long employeeId, Long storeId, String orderNo, String resourceRef) {
        RemoteStoreAccessVo access = validateStoreAccess(employeeId, storeId);
        if (!access.isAllowed() || access.getPermissions().stream()
            .noneMatch(permission -> permission.equals("store:*") || permission.equals("store:evidence:list"))) {
            return false;
        }
        MallOrder order = orderMapper.selectOne(QueryBuilder.lambda(MallOrder.class)
            .eq(true, MallOrder::getOrderNo, orderNo).build());
        String prefix = "oss://store/evidence/" + orderNo + "/";
        return order != null && storeId.equals(order.getStoreId()) && resourceRef != null
            && resourceRef.startsWith(prefix) && !resourceRef.contains("..");
    }
}
