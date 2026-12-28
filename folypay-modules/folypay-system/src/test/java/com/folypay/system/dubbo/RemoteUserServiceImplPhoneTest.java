package com.folypay.system.dubbo;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.folypay.common.core.enums.UserStatus;
import com.folypay.common.core.exception.user.UserException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.system.api.model.LoginUser;
import com.folypay.system.domain.SysUser;
import com.folypay.system.domain.vo.SysUserVo;
import com.folypay.system.mapper.SysUserMapper;
import com.folypay.system.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class RemoteUserServiceImplPhoneTest {

    @Mock private ISysUserService userService;
    @Mock private ISysPermissionService permissionService;
    @Mock private ISysConfigService configService;
    @Mock private ISysRoleService roleService;
    @Mock private ISysDeptService deptService;
    @Mock private ISysPostService postService;
    @Mock private SysUserMapper userMapper;
    private LambdaCrudChainWrapper<SysUser, SysUserVo> chain;

    private RemoteUserServiceImpl service;

    @BeforeEach
    void setUp() {
        chain = fluentChain();
        service = new RemoteUserServiceImpl(userService, permissionService, configService, roleService,
            deptService, postService, userMapper);
        lenient().when(userMapper.lambda()).thenReturn(chain);
        lenient().when(permissionService.getMenuPermission(anyLong())).thenReturn(Set.of());
        lenient().when(permissionService.getRolePermission(anyLong())).thenReturn(Set.of());
        lenient().when(permissionService.getDataScopeRoleMap(any())).thenReturn(Map.of());
        lenient().when(roleService.selectRolesByUserId(anyLong())).thenReturn(List.of());
        lenient().when(postService.selectPostsByUserId(anyLong())).thenReturn(List.of());
    }

    private static LambdaCrudChainWrapper<SysUser, SysUserVo> fluentChain() {
        return mock(LambdaCrudChainWrapper.class, invocation -> {
            String name = invocation.getMethod().getName();
            if (List.of("eq", "ne", "in", "neIfPresent", "eqIfPresent", "set").contains(name)) {
                return invocation.getMock();
            }
            return Answers.RETURNS_DEFAULTS.answer(invocation);
        });
    }

    @Test
    void passwordLoginResolvesBoundPhoneFromCanonicalOrLocalFormat() {
        SysUserVo user = user(7L, "525121233333");
        when(chain.voOne()).thenReturn(null);
        when(chain.voList()).thenReturn(List.of(user));

        LoginUser loginUser = service.getUserInfo("+52 512 123 3333");

        assertEquals(7L, loginUser.getUserId());
        assertEquals("525121233333", loginUser.getUsername());
        ArgumentCaptor<Collection<?>> candidates = ArgumentCaptor.forClass(Collection.class);
        verify(chain).in(any(SFunction.class), candidates.capture());
        assertTrue(candidates.getValue().containsAll(List.of(
            "+52 512 123 3333", "525121233333", "+525121233333", "5121233333")));
    }

    @Test
    void usernameLoginStillMatchesExactUsernameBeforePhoneFallback() {
        SysUserVo user = user(8L, null);
        user.setUserName("legacy-user");
        when(chain.voOne()).thenReturn(user);

        LoginUser loginUser = service.getUserInfo("legacy-user");

        assertEquals(8L, loginUser.getUserId());
        assertEquals("legacy-user", loginUser.getUsername());
        verify(chain, never()).voList();
    }

    @Test
    void missingOrAmbiguousPhoneMatchIsRejected() {
        when(chain.voOne()).thenReturn(null);
        when(chain.voList()).thenReturn(List.of());
        assertThrows(UserException.class, () -> service.getUserInfo("5121233333"));

        when(chain.voList()).thenReturn(List.of(user(7L, "525121233333"), user(9L, "525121233333")));
        assertThrows(UserException.class, () -> service.getUserInfoByPhoneNumber("5121233333"));
    }

    @Test
    void smsLoginPhoneLookupRejectsInvalidNumberAndDisabledAccount() {
        assertThrows(UserException.class, () -> service.getUserInfoByPhoneNumber("bad"));

        SysUserVo disabled = user(7L, "525121233333");
        disabled.setStatus(UserStatus.DISABLE.getCode());
        when(chain.voList()).thenReturn(List.of(disabled));
        assertThrows(UserException.class, () -> service.getUserInfoByPhoneNumber("5121233333"));
    }

    @Test
    void bindUserPhoneDelegatesCurrentUserIdValidationToSystemService() {
        when(userMapper.selectVoById(7L)).thenReturn(user(7L, null));
        when(userService.updateUserPhone(7L, "525121233333")).thenReturn(1);

        assertTrue(service.bindUserPhone(7L, "525121233333"));
        verify(userService).updateUserPhone(7L, "525121233333");

        assertThrows(UserException.class, () -> service.bindUserPhone(null, "525121233333"));
        when(userMapper.selectVoById(99L)).thenReturn(null);
        assertThrows(UserException.class, () -> service.bindUserPhone(99L, "525121233333"));
        verify(userService, times(1)).updateUserPhone(anyLong(), any());
    }

    private SysUserVo user(Long userId, String phone) {
        SysUserVo user = new SysUserVo();
        user.setUserId(userId);
        user.setUserName(phone == null ? "user-" + userId : phone);
        user.setNickName("Customer");
        user.setUserType("app_user");
        user.setPhoneNumber(phone);
        user.setStatus(UserStatus.OK.getCode());
        return user;
    }
}
