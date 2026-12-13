package com.folypay.mall.service.impl;

import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.mall.domain.MallMember;
import com.folypay.mall.domain.bo.MallMemberBo;
import com.folypay.mall.domain.vo.MallMemberVo;
import com.folypay.mall.mapper.MallMemberMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客户商城偏好单元测试(读取/新建保存/更新保存/只更新提交字段)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class MallMemberServiceImplTest {

    @Mock
    private MallMemberMapper memberMapper;

    @Mock
    private LambdaCrudChainWrapper<MallMember, MallMemberVo> memberWrapper;

    @InjectMocks
    @Spy
    private MallMemberServiceImpl memberService;

    private void mockFind(MallMember member) {
        lenient().doReturn(7L).when(memberService).currentUserId();
        when(memberMapper.lambda()).thenReturn(memberWrapper);
        when(memberWrapper.eq(any(), any())).thenReturn(memberWrapper);
        when(memberWrapper.one()).thenReturn(member);
    }

    @Test
    void testQuery_WhenNoRecord_ThenEmptyPreference() {
        mockFind(null);

        MallMemberVo vo = memberService.queryMyPreference();

        assertNull(vo.getLang());
        assertNull(vo.getDefaultStoreId());
    }

    @Test
    void testQuery_WhenRecordExists_ThenReturned() {
        MallMember member = new MallMember();
        member.setLang("zh");
        member.setDefaultStoreId(3L);
        member.setLastLatitude(new BigDecimal("19.4"));
        mockFind(member);

        MallMemberVo vo = memberService.queryMyPreference();

        assertEquals("zh", vo.getLang());
        assertEquals(3L, vo.getDefaultStoreId());
        assertEquals(new BigDecimal("19.4"), vo.getLastLatitude());
    }

    @Test
    void testSave_WhenNoRecord_ThenInsertForCurrentCustomer() {
        mockFind(null);
        when(memberMapper.insert(any(MallMember.class))).thenReturn(1);
        MallMemberBo bo = new MallMemberBo();
        bo.setLang("zh");
        bo.setDefaultStoreId(5L);

        assertTrue(memberService.saveMyPreference(bo));

        ArgumentCaptor<MallMember> captor = ArgumentCaptor.forClass(MallMember.class);
        verify(memberMapper).insert(captor.capture());
        assertEquals(7L, captor.getValue().getUserId());
        assertEquals("zh", captor.getValue().getLang());
        assertEquals(5L, captor.getValue().getDefaultStoreId());
        verify(memberMapper, never()).updateById(any(MallMember.class));
    }

    @Test
    void testSave_WhenRecordExists_OnlySubmittedFieldsUpdated() {
        MallMember member = new MallMember();
        member.setMemberId(1L);
        member.setUserId(7L);
        member.setLang("es");
        member.setDefaultStoreId(3L);
        mockFind(member);
        when(memberMapper.updateById(any(MallMember.class))).thenReturn(1);
        MallMemberBo bo = new MallMemberBo();
        bo.setLang("zh");
        bo.setLastLatitude(new BigDecimal("19.4"));
        bo.setLastLongitude(new BigDecimal("-99.1"));

        assertTrue(memberService.saveMyPreference(bo));

        ArgumentCaptor<MallMember> captor = ArgumentCaptor.forClass(MallMember.class);
        verify(memberMapper).updateById(captor.capture());
        assertEquals("zh", captor.getValue().getLang());
        // 未提交常用门店,保持原值
        assertEquals(3L, captor.getValue().getDefaultStoreId());
        assertEquals(new BigDecimal("19.4"), captor.getValue().getLastLatitude());
        assertNotNull(captor.getValue().getLastLocateTime());
        verify(memberMapper, never()).insert(any(MallMember.class));
    }

    @Test
    void testSave_WhenOnlyOneCoordinate_ThenLocationNotUpdated() {
        MallMember member = new MallMember();
        member.setMemberId(1L);
        mockFind(member);
        when(memberMapper.updateById(any(MallMember.class))).thenReturn(1);
        MallMemberBo bo = new MallMemberBo();
        bo.setLastLatitude(new BigDecimal("19.4"));

        memberService.saveMyPreference(bo);

        ArgumentCaptor<MallMember> captor = ArgumentCaptor.forClass(MallMember.class);
        verify(memberMapper).updateById(captor.capture());
        assertNull(captor.getValue().getLastLatitude());
        assertNull(captor.getValue().getLastLocateTime());
    }

}
