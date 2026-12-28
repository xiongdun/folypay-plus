package com.folypay.system.service.impl;

import com.baomidou.lock.LockInfo;
import com.baomidou.lock.LockTemplate;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.system.domain.SysUser;
import com.folypay.system.domain.bo.SysUserBo;
import com.folypay.system.domain.vo.SysUserVo;
import com.folypay.system.mapper.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class SysUserServiceImplPhoneTest {

    @Mock private SysUserMapper userMapper;
    @Mock private SysDeptMapper deptMapper;
    @Mock private SysRoleMapper roleMapper;
    @Mock private SysPostMapper postMapper;
    @Mock private SysUserRoleMapper userRoleMapper;
    @Mock private SysUserPostMapper userPostMapper;
    private LambdaCrudChainWrapper<SysUser, SysUserVo> chain;

    private SysUserServiceImpl service;

    @BeforeEach
    void setUp() {
        chain = fluentChain();
        service = new SysUserServiceImpl(userMapper, deptMapper, roleMapper, postMapper, userRoleMapper, userPostMapper);
        when(userMapper.lambda()).thenReturn(chain);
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
    void updateUserPhoneNormalizesNumberChecksCandidatesAndLocks() {
        LockTemplate lockTemplate = mock(LockTemplate.class);
        LockInfo lockInfo = mock(LockInfo.class);
        when(lockTemplate.lock("sys:user:phone:525121233333", -1L, -1L)).thenReturn(lockInfo);
        ReflectionTestUtils.setField(service, "lockTemplate", lockTemplate);
        when(chain.exists()).thenReturn(false);
        when(chain.updateCount()).thenReturn(1);

        int rows = service.updateUserPhone(7L, "+52 (512) 123-3333");

        assertEquals(1, rows);
        ArgumentCaptor<Collection<?>> candidates = ArgumentCaptor.forClass(Collection.class);
        verify(chain).in(any(SFunction.class), candidates.capture());
        assertTrue(candidates.getValue().containsAll(List.of(
            "525121233333", "+525121233333", "5121233333")));
        verify(chain).set(any(SFunction.class), eq("525121233333"));
        verify(chain).eq(any(SFunction.class), eq(7L));
        verify(lockTemplate).lock("sys:user:phone:525121233333", -1L, -1L);
        verify(lockTemplate).releaseLock(lockInfo);
    }

    @Test
    void differentFormatDuplicatePhoneIsRejectedWithoutUpdating() {
        when(chain.exists()).thenReturn(true);

        ServiceException error = assertThrows(ServiceException.class,
            () -> service.updateUserPhone(7L, "512 123 3333"));

        assertEquals("手机号码已存在", error.getMessage());
        verify(chain, never()).set(any(SFunction.class), any());
        verify(chain, never()).updateCount();
    }

    @Test
    void registrationPathRejectsDuplicatePhoneBeforeCreatingUser() {
        SysUserBo user = new SysUserBo();
        user.setUserName("525121233333");
        user.setNickName("525121233333");
        user.setPhoneNumber("5121233333");
        when(chain.exists()).thenReturn(true);

        ServiceException error = assertThrows(ServiceException.class, () -> service.registerUser(user));

        assertEquals("手机号码已存在", error.getMessage());
        ArgumentCaptor<Collection<?>> candidates = ArgumentCaptor.forClass(Collection.class);
        verify(chain).in(any(SFunction.class), candidates.capture());
        assertTrue(candidates.getValue().contains("525121233333"));
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void checkPhoneUniqueRejectsWhenAnyNormalizedCandidateExistsAndAllowsBlank() {
        when(chain.exists()).thenReturn(true);
        SysUserBo user = new SysUserBo();
        user.setUserId(7L);
        user.setPhoneNumber("+52 512 123 3333");
        assertFalse(service.checkPhoneUnique(user));
        verify(chain).neIfPresent(any(SFunction.class), eq(7L));

        assertTrue(service.checkPhoneUnique(new SysUserBo()));
    }

    @Test
    void selectUserByPhoneNumberReturnsOnlyUnambiguousMatch() {
        SysUserVo matched = new SysUserVo();
        matched.setUserId(7L);
        when(chain.voList()).thenReturn(List.of(matched));
        assertEquals(7L, service.selectUserByPhoneNumber("512 123 3333").getUserId());
        assertNull(service.selectUserByPhoneNumber(" "));

        when(chain.voList()).thenReturn(List.of(new SysUserVo(), new SysUserVo()));
        assertNull(service.selectUserByPhoneNumber("5121233333"));
    }
}
