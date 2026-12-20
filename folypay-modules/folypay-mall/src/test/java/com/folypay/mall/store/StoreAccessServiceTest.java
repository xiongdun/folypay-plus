package com.folypay.mall.store;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.store.domain.StoreEmployee;
import com.folypay.mall.store.domain.StoreEmployeeStore;
import com.folypay.mall.store.mapper.StoreEmployeeMapper;
import com.folypay.mall.store.mapper.StoreEmployeeStoreMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreSession;
import com.folypay.mall.store.service.StoreSessionProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoreAccessServiceTest {
    @Mock private StoreSessionProvider sessionProvider;
    @Mock private StoreEmployeeStoreMapper employeeStoreMapper;
    @Mock private StoreEmployeeMapper employeeMapper;
    @Mock private MallStoreMapper storeMapper;
    private StoreAccessService service;
    private StoreEmployee employee;
    private StoreEmployeeStore mapping;
    private MallStore store;

    @BeforeEach
    void setUp() {
        service = new StoreAccessService(sessionProvider, employeeStoreMapper, employeeMapper, storeMapper);
        when(sessionProvider.current()).thenReturn(new StoreSession(10L, 2L, Set.of()));
        employee = new StoreEmployee();
        employee.setEmployeeId(10L);
        employee.setStatus(EnableStatusEnum.ENABLE.getCode());
        mapping = new StoreEmployeeStore();
        mapping.setEmployeeId(10L);
        mapping.setStoreId(2L);
        mapping.setStatus(EnableStatusEnum.ENABLE.getCode());
        mapping.setPermissions("store:order:list");
        store = new MallStore();
        store.setStoreId(2L);
        store.setStatus(EnableStatusEnum.ENABLE.getCode());
        when(employeeMapper.selectById(10L)).thenReturn(employee);
        when(employeeStoreMapper.selectOne(any())).thenReturn(mapping);
        when(storeMapper.selectById(2L)).thenReturn(store);
    }

    @Test
    void validEmployeeAndStoreCanReadButCannotWriteWithoutPermission() {
        assertEquals(2L, service.require("store:order:list").storeId());
        assertThrows(ServiceException.class, () -> service.require("store:delivery:create"));
    }

    @Test
    void disabledEmployeeOrStoreRevokesInFlightSessionImmediately() {
        employee.setStatus("DISABLED");
        assertThrows(ServiceException.class, () -> service.require("store:order:list"));
        employee.setStatus(EnableStatusEnum.ENABLE.getCode());
        store.setStatus("DISABLED");
        assertThrows(ServiceException.class, () -> service.require("store:order:list"));
    }
}
