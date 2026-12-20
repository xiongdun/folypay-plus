package com.folypay.auth.store;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.api.RemoteStoreEmployeeService;
import com.folypay.mall.api.domain.store.RemoteStoreAccessVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 双阶段登录契约测试，不需要启动 Sa-Token 或 FOAL。 */
@ExtendWith(MockitoExtension.class)
class StoreAuthServiceTest {
    @Mock
    private RemoteStoreEmployeeService remoteService;
    @Mock
    private StoreTokenIssuer tokenIssuer;
    private MemoryContextStore contextStore;
    private StoreAuthService service;

    @BeforeEach
    void setUp() {
        contextStore = new MemoryContextStore();
        service = new StoreAuthService(contextStore, tokenIssuer);
        ReflectionTestUtils.setField(service, "remoteStoreEmployeeService", remoteService);
    }

    @Test
    void singleStoreStillIssuesOnlyTemporaryContextAtFirstStage() {
        when(remoteService.authenticate(any())).thenReturn(authentication(1L));
        StoreAuthModels.LoginRequest request = loginRequest();
        StoreAuthModels.LoginResponse response = service.login(request);
        assertFalse(response.isSelectionRequired());
        assertEquals(1, response.getStores().size());
        assertNotNull(response.getLoginContext());
        verifyNoInteractions(tokenIssuer);
    }

    @Test
    void multipleStoresRequireSelectionAndTokenContainsEmployeeStoreClient() {
        when(remoteService.authenticate(any())).thenReturn(authentication(1L, 2L));
        StoreAuthModels.LoginResponse login = service.login(loginRequest());
        assertTrue(login.isSelectionRequired());
        StoreAuthModels.SelectStoreRequest select = new StoreAuthModels.SelectStoreRequest();
        select.setLoginContext(login.getLoginContext());
        select.setStoreId(2L);
        select.setClientId("store-pc");
        RemoteStoreAccessVo access = access(true);
        when(remoteService.validateStoreAccess(10L, 2L)).thenReturn(access);
        StoreAuthModels.StoreSessionResponse issued = new StoreAuthModels.StoreSessionResponse();
        issued.setAccessToken("store-token");
        issued.setEmployeeId(10L);
        issued.setStoreId(2L);
        issued.setClientType("STORE_PC");
        when(tokenIssuer.issue(access, "store-pc")).thenReturn(issued);
        assertSame(issued, service.selectStore(select));
        assertNull(contextStore.consume(cn.hutool.crypto.digest.DigestUtil.sha256Hex(login.getLoginContext())));
    }

    @Test
    void disabledStoreExpiredContextAndBadCredentialsAreRejected() {
        when(remoteService.authenticate(any())).thenReturn(authentication(1L));
        StoreAuthModels.LoginResponse login = service.login(loginRequest());
        StoreAuthModels.SelectStoreRequest select = new StoreAuthModels.SelectStoreRequest();
        select.setLoginContext(login.getLoginContext());
        select.setStoreId(1L);
        select.setClientId("store-pc");
        when(remoteService.validateStoreAccess(10L, 1L)).thenReturn(access(false));
        assertThrows(ServiceException.class, () -> service.selectStore(select));
        verifyNoInteractions(tokenIssuer);

        when(remoteService.authenticate(any())).thenThrow(new ServiceException("bad credentials"));
        assertThrows(ServiceException.class, () -> service.login(loginRequest()));

        reset(remoteService);
        when(remoteService.authenticate(any())).thenReturn(authentication(1L));
        StoreAuthModels.LoginResponse expired = service.login(loginRequest());
        contextStore.context.setExpireAt(LocalDateTime.now().minusSeconds(1));
        select.setLoginContext(expired.getLoginContext());
        assertThrows(ServiceException.class, () -> service.selectStore(select));
    }

    private StoreAuthModels.LoginRequest loginRequest() {
        StoreAuthModels.LoginRequest request = new StoreAuthModels.LoginRequest();
        request.setUsername("employee");
        request.setPassword("secret");
        request.setClientId("store-pc");
        return request;
    }

    private RemoteStoreEmployeeAuthVo authentication(Long... storeIds) {
        RemoteStoreEmployeeAuthVo result = new RemoteStoreEmployeeAuthVo();
        result.setEmployeeId(10L);
        result.setEmployeeName("Employee");
        result.setStores(java.util.Arrays.stream(storeIds).map(id -> {
            RemoteStoreEmployeeAuthVo.StoreOption option = new RemoteStoreEmployeeAuthVo.StoreOption();
            option.setStoreId(id);
            option.setStoreName("Store " + id);
            return option;
        }).toList());
        return result;
    }

    private RemoteStoreAccessVo access(boolean allowed) {
        RemoteStoreAccessVo result = new RemoteStoreAccessVo();
        result.setAllowed(allowed);
        result.setEmployeeId(10L);
        result.setStoreId(1L);
        return result;
    }

    private static class MemoryContextStore implements StoreLoginContextStore {
        private final Map<String, StoreLoginContext> values = new HashMap<>();
        private StoreLoginContext context;

        @Override
        public void save(String hash, StoreLoginContext value, Duration ttl) {
            values.put(hash, value);
            context = value;
        }

        @Override
        public StoreLoginContext get(String hash) {
            return values.get(hash);
        }

        @Override
        public StoreLoginContext consume(String hash) {
            return values.remove(hash);
        }
    }
}
