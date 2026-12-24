package com.folypay.mall.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.domain.bo.StoreEmployeeBo;
import com.folypay.mall.domain.vo.StoreEmployeeVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.service.IStoreEmployeeAdminService;
import com.folypay.mall.store.domain.StoreEmployee;
import com.folypay.mall.store.domain.StoreEmployeeStore;
import com.folypay.mall.store.mapper.StoreEmployeeMapper;
import com.folypay.mall.store.mapper.StoreEmployeeStoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 后台门店员工维护实现。 */
@Service
@RequiredArgsConstructor
public class StoreEmployeeAdminServiceImpl implements IStoreEmployeeAdminService {
    private static final String ENABLE = EnableStatusEnum.ENABLE.getCode();
    private static final String DISABLE = EnableStatusEnum.DISABLE.getCode();
    private static final Set<String> PERMISSIONS = Set.of("store:*", "store:visit:verify",
        "store:order:create", "store:order:list", "store:collection:offline", "store:collection:refund",
        "store:delivery:create", "store:delivery:recover", "store:evidence:edit", "store:evidence:list",
        "store:audit:list");

    private final StoreEmployeeMapper employeeMapper;
    private final StoreEmployeeStoreMapper employeeStoreMapper;
    private final MallStoreMapper storeMapper;

    @Override
    public List<StoreEmployeeVo> list(String username, String employeeName, String status, Long storeId) {
        LambdaQueryWrapper<StoreEmployee> query = Wrappers.<StoreEmployee>lambdaQuery()
            .like(StringUtils.isNotBlank(username), StoreEmployee::getUsername, username == null ? null : username.trim())
            .like(StringUtils.isNotBlank(employeeName), StoreEmployee::getEmployeeName,
                employeeName == null ? null : employeeName.trim())
            .eq(StringUtils.isNotBlank(status), StoreEmployee::getStatus, status)
            .orderByDesc(StoreEmployee::getCreateTime).orderByDesc(StoreEmployee::getEmployeeId);
        List<StoreEmployee> employees = employeeMapper.selectList(query);
        if (storeId != null) {
            Set<Long> employeeIds = new LinkedHashSet<>();
            for (StoreEmployeeStore mapping : employeeStoreMapper.selectList(Wrappers.<StoreEmployeeStore>lambdaQuery()
                .eq(StoreEmployeeStore::getStoreId, storeId))) {
                employeeIds.add(mapping.getEmployeeId());
            }
            employees = employees.stream().filter(item -> employeeIds.contains(item.getEmployeeId())).toList();
        }
        List<StoreEmployeeVo> result = new ArrayList<>();
        for (StoreEmployee employee : employees) result.add(toVo(employee));
        return result;
    }

    @Override
    public StoreEmployeeVo detail(Long employeeId) {
        StoreEmployee employee = employeeMapper.selectById(employeeId);
        if (employee == null) throw new ServiceException("门店员工不存在");
        return toVo(employee);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean create(StoreEmployeeBo bo) {
        String username = normalizeUsername(bo.getUsername());
        ensureUsernameAvailable(username, null);
        if (StringUtils.isBlank(bo.getPassword()) || bo.getPassword().length() < 8
            || bo.getPassword().length() > 72) {
            throw new ServiceException("密码长度必须为8到72个字符");
        }
        List<Long> storeIds = validateStoresAndPermissions(bo);
        LocalDateTime now = MallTime.now();
        StoreEmployee employee = new StoreEmployee();
        employee.setEmployeeId(IdWorker.getId());
        employee.setUsername(username);
        employee.setPasswordHash(BCrypt.hashpw(bo.getPassword(), BCrypt.gensalt()));
        employee.setEmployeeName(bo.getEmployeeName().trim());
        employee.setStatus(normalizeStatus(bo.getStatus()));
        employee.setChannel("INTERNAL");
        employee.setCreateTime(now);
        employeeMapper.insert(employee);
        saveGrants(employee.getEmployeeId(), storeIds, normalizePermissions(bo.getPermissions()), now);
        bo.setEmployeeId(employee.getEmployeeId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean update(StoreEmployeeBo bo) {
        if (bo.getEmployeeId() == null) throw new ServiceException("员工ID不能为空");
        StoreEmployee employee = employeeMapper.selectById(bo.getEmployeeId());
        if (employee == null) throw new ServiceException("门店员工不存在");
        String username = normalizeUsername(bo.getUsername());
        ensureUsernameAvailable(username, employee.getEmployeeId());
        List<Long> storeIds = validateStoresAndPermissions(bo);
        LocalDateTime now = MallTime.now();
        String passwordHash = null;
        if (StringUtils.isNotBlank(bo.getPassword())) {
            if (bo.getPassword().length() < 8 || bo.getPassword().length() > 72) {
                throw new ServiceException("密码长度必须为8到72个字符");
            }
            passwordHash = BCrypt.hashpw(bo.getPassword(), BCrypt.gensalt());
        }
        int updated = employeeMapper.update(null, Wrappers.<StoreEmployee>lambdaUpdate()
            .set(StoreEmployee::getUsername, username)
            .set(StoreEmployee::getEmployeeName, bo.getEmployeeName().trim())
            .set(StoreEmployee::getStatus, normalizeStatus(bo.getStatus()))
            .set(passwordHash != null, StoreEmployee::getPasswordHash, passwordHash)
            .set(StoreEmployee::getUpdateTime, now)
            .eq(StoreEmployee::getEmployeeId, employee.getEmployeeId()));
        if (updated != 1) throw new ServiceException("门店员工更新失败");
        employeeStoreMapper.delete(Wrappers.<StoreEmployeeStore>lambdaQuery()
            .eq(StoreEmployeeStore::getEmployeeId, employee.getEmployeeId()));
        saveGrants(employee.getEmployeeId(), storeIds, normalizePermissions(bo.getPermissions()), now);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean disable(Long employeeId) {
        StoreEmployee employee = employeeMapper.selectById(employeeId);
        if (employee == null) throw new ServiceException("门店员工不存在");
        LocalDateTime now = MallTime.now();
        employeeMapper.update(null, Wrappers.<StoreEmployee>lambdaUpdate()
            .set(StoreEmployee::getStatus, DISABLE).set(StoreEmployee::getUpdateTime, now)
            .eq(StoreEmployee::getEmployeeId, employeeId));
        employeeStoreMapper.update(null, Wrappers.<StoreEmployeeStore>lambdaUpdate()
            .set(StoreEmployeeStore::getStatus, DISABLE).set(StoreEmployeeStore::getUpdateTime, now)
            .eq(StoreEmployeeStore::getEmployeeId, employeeId));
        return true;
    }

    private void ensureUsernameAvailable(String username, Long currentId) {
        StoreEmployee existing = employeeMapper.selectOne(Wrappers.<StoreEmployee>lambdaQuery()
            .eq(StoreEmployee::getUsername, username).last("limit 1"));
        if (existing != null && !existing.getEmployeeId().equals(currentId)) {
            throw new ServiceException("登录账号已存在");
        }
    }

    private List<Long> validateStoresAndPermissions(StoreEmployeeBo bo) {
        if (bo.getStoreIds() == null || bo.getStoreIds().isEmpty()) {
            throw new ServiceException("至少授权一个门店");
        }
        List<Long> storeIds = bo.getStoreIds().stream().distinct().toList();
        for (Long storeId : storeIds) {
            MallStore store = storeMapper.selectById(storeId);
            if (store == null || !ENABLE.equals(store.getStatus())) {
                throw new ServiceException("授权门店不存在或未启用: " + storeId);
            }
        }
        return storeIds;
    }

    private List<String> normalizePermissions(List<String> requested) {
        List<String> result = requested == null ? List.of() : requested.stream()
            .filter(StringUtils::isNotBlank).map(String::trim).distinct().toList();
        if (result.isEmpty()) {
            result = List.of("store:visit:verify", "store:order:create", "store:collection:offline",
                "store:delivery:create");
        }
        for (String permission : result) {
            if (!PERMISSIONS.contains(permission)) throw new ServiceException("不支持的门店权限: " + permission);
        }
        return result;
    }

    private void saveGrants(Long employeeId, List<Long> storeIds, List<String> permissions, LocalDateTime now) {
        for (Long storeId : storeIds) {
            StoreEmployeeStore grant = new StoreEmployeeStore();
            grant.setMappingId(IdWorker.getId());
            grant.setEmployeeId(employeeId);
            grant.setStoreId(storeId);
            grant.setStatus(ENABLE);
            grant.setPermissions(String.join(",", permissions));
            grant.setCreateTime(now);
            employeeStoreMapper.insert(grant);
        }
    }

    private String normalizeUsername(String value) {
        if (StringUtils.isBlank(value)) throw new ServiceException("登录账号不能为空");
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeStatus(String value) {
        if (DISABLE.equals(value)) return DISABLE;
        if (!ENABLE.equals(value)) throw new ServiceException("员工状态不合法");
        return ENABLE;
    }

    private StoreEmployeeVo toVo(StoreEmployee employee) {
        StoreEmployeeVo vo = new StoreEmployeeVo();
        vo.setEmployeeId(employee.getEmployeeId());
        vo.setUsername(employee.getUsername());
        vo.setEmployeeName(employee.getEmployeeName());
        vo.setStatus(employee.getStatus());
        vo.setChannel(employee.getChannel());
        vo.setCreateTime(employee.getCreateTime());
        List<StoreEmployeeStore> grants = employeeStoreMapper.selectList(Wrappers.<StoreEmployeeStore>lambdaQuery()
            .eq(StoreEmployeeStore::getEmployeeId, employee.getEmployeeId()));
        for (StoreEmployeeStore grant : grants) {
            vo.getStoreIds().add(grant.getStoreId());
            MallStore store = storeMapper.selectById(grant.getStoreId());
            vo.getStoreNames().add(store == null ? String.valueOf(grant.getStoreId()) : store.getNameZh());
            if (StringUtils.isNotBlank(grant.getPermissions())) {
                for (String permission : grant.getPermissions().split(",")) {
                    if (StringUtils.isNotBlank(permission) && !vo.getPermissions().contains(permission.trim())) {
                        vo.getPermissions().add(permission.trim());
                    }
                }
            }
        }
        return vo;
    }
}
