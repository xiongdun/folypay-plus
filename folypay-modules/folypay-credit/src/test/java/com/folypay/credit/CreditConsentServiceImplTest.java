package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.vo.CreditCustomerConsentVo;
import com.folypay.credit.enums.ConsentMethodEnum;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.service.impl.CreditConsentServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 授权记录单元测试(保存/撤回/有效性校验/默认同意方式)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class CreditConsentServiceImplTest {

    @Mock
    private CreditCustomerConsentMapper consentMapper;

    @Mock
    private LambdaCrudChainWrapper<CreditCustomerConsent, CreditCustomerConsentVo> consentWrapper;

    @Spy
    private CreditBehaviorProperties behaviorProperties = new CreditBehaviorProperties();

    @InjectMocks
    private CreditConsentServiceImpl consentService;

    private CustomerBasicInfo basic() {
        CustomerBasicInfo basic = new CustomerBasicInfo();
        basic.setDocumentType("INE");
        basic.setDocumentNumber("INE123");
        basic.setCustomerName("Juan Perez");
        return basic;
    }

    @Test
    void testSaveConsents() {
        ConsentInfo info = new ConsentInfo();
        info.setConsentType("CONTACT_BOOK");
        info.setConsentMethod(ConsentMethodEnum.EXPRESS.getCode());
        info.setEvidence("sig-1");
        List<CreditCustomerConsent> saved = consentService.saveConsents(List.of(info), 1L, 100L, basic());
        assertEquals(1, saved.size());
        ArgumentCaptor<CreditCustomerConsent> captor = ArgumentCaptor.forClass(CreditCustomerConsent.class);
        verify(consentMapper).insert(captor.capture());
        CreditCustomerConsent entity = captor.getValue();
        assertEquals(1L, entity.getApplyId());
        assertEquals(100L, entity.getCustomerId());
        assertEquals("INE123", entity.getDocumentNumber());
        assertEquals("CONTACT_BOOK", entity.getConsentType());
        assertEquals("sig-1", entity.getEvidence());
        assertNotNull(entity.getConsentTime());
        assertNull(entity.getRevokedTime());
    }

    @Test
    void testSaveConsents_InvalidMethod() {
        ConsentInfo info = new ConsentInfo();
        info.setConsentType("CONTACT_BOOK");
        info.setConsentMethod("UNKNOWN");
        assertThrows(ServiceException.class,
            () -> consentService.saveConsents(List.of(info), 1L, 100L, basic()));
        verify(consentMapper, never()).insert(any(CreditCustomerConsent.class));
    }

    @Test
    void testRevokeConsent() {
        CreditCustomerConsent consent = new CreditCustomerConsent();
        consent.setId(9L);
        when(consentMapper.selectById(9L)).thenReturn(consent);
        consentService.revokeConsent(9L);
        assertNotNull(consent.getRevokedTime());
        verify(consentMapper).updateById(consent);
        // 再次撤回不重复更新
        consentService.revokeConsent(9L);
        verify(consentMapper, times(1)).updateById(consent);
    }

    @Test
    void testRevokeActiveConsentsOnlyTouchesRequestedApplyAndType() {
        CreditCustomerConsent first = new CreditCustomerConsent();
        first.setId(21L);
        CreditCustomerConsent second = new CreditCustomerConsent();
        second.setId(22L);
        when(consentMapper.lambda()).thenReturn(consentWrapper);
        when(consentWrapper.eq(any(), any())).thenReturn(consentWrapper);
        when(consentWrapper.isNull(any())).thenReturn(consentWrapper);
        when(consentWrapper.list()).thenReturn(List.of(first, second));

        consentService.revokeActiveConsents(1L, "IDENTITY_VERIFICATION");

        assertNotNull(first.getRevokedTime());
        assertNotNull(second.getRevokedTime());
        verify(consentMapper).updateById(first);
        verify(consentMapper).updateById(second);
    }

    private CreditCustomerConsent stored(String method, String evidence) {
        CreditCustomerConsent consent = new CreditCustomerConsent();
        consent.setId(9L);
        consent.setApplyId(1L);
        consent.setConsentType("CONTACT_BOOK");
        consent.setConsentMethod(method);
        consent.setEvidence(evidence);
        when(consentMapper.selectById(9L)).thenReturn(consent);
        return consent;
    }

    @Test
    void testRequireValidConsent_DefaultRequiresExpress() {
        // 未配置同意方式的授权类型, 默认要求明示同意: 默示被拒绝, 明示通过
        stored(ConsentMethodEnum.TACIT.getCode(), "sig-1");
        ServiceException ex = assertThrows(ServiceException.class,
            () -> consentService.requireValidConsent(9L, 1L, "CONTACT_BOOK"));
        assertTrue(ex.getMessage().contains("EXPRESS"));
        stored(ConsentMethodEnum.EXPRESS.getCode(), "sig-1");
        assertEquals(9L, consentService.requireValidConsent(9L, 1L, "CONTACT_BOOK").getId());
    }

    @Test
    void testRequireActiveValidConsentSelectsLatestValidUnrevokedRecord() {
        CreditCustomerConsent newestInvalid = new CreditCustomerConsent();
        newestInvalid.setId(10L);
        newestInvalid.setApplyId(1L);
        newestInvalid.setConsentType("BEHAVIOR_EVENT");
        CreditCustomerConsent olderValid = new CreditCustomerConsent();
        olderValid.setId(9L);
        olderValid.setApplyId(1L);
        olderValid.setConsentType("BEHAVIOR_EVENT");
        olderValid.setConsentMethod(ConsentMethodEnum.EXPRESS.getCode());
        olderValid.setEvidence("sig-9");
        when(consentMapper.lambda()).thenReturn(consentWrapper);
        when(consentWrapper.eq(any(), any())).thenReturn(consentWrapper);
        when(consentWrapper.isNull(any())).thenReturn(consentWrapper);
        when(consentWrapper.orderByDesc(
            org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<
                CreditCustomerConsent, ?>>any())).thenReturn(consentWrapper);
        when(consentWrapper.list()).thenReturn(List.of(newestInvalid, olderValid));
        when(consentMapper.selectById(10L)).thenReturn(newestInvalid);
        when(consentMapper.selectById(9L)).thenReturn(olderValid);

        CreditCustomerConsent selected = consentService.requireActiveValidConsent(1L, "BEHAVIOR_EVENT");

        assertEquals(9L, selected.getId());
    }

    @Test
    void testRequireValidConsent_Revoked() {
        CreditCustomerConsent consent = stored(ConsentMethodEnum.EXPRESS.getCode(), "sig-1");
        consent.setRevokedTime(LocalDateTime.now());
        ServiceException ex = assertThrows(ServiceException.class,
            () -> consentService.requireValidConsent(9L, 1L, "CONTACT_BOOK"));
        assertTrue(ex.getMessage().contains("撤回"));
    }

    @Test
    void testRequireValidConsent_ConfiguredRequiresWritten() {
        behaviorProperties.getConsentMethods().put("SENSITIVE_DATA", ConsentMethodEnum.EXPRESS_WRITTEN.getCode());
        stored(ConsentMethodEnum.EXPRESS.getCode(), "sig-1");
        assertThrows(ServiceException.class,
            () -> consentService.requireValidConsent(9L, 1L, "SENSITIVE_DATA"));
    }

    @Test
    void testRequireValidConsent_MissingEvidenceOrOtherApply() {
        stored(ConsentMethodEnum.EXPRESS.getCode(), null);
        assertThrows(ServiceException.class, () -> consentService.requireValidConsent(9L, 1L, "CONTACT_BOOK"));
        stored(ConsentMethodEnum.EXPRESS.getCode(), "sig-1");
        assertThrows(ServiceException.class, () -> consentService.requireValidConsent(9L, 2L, "CONTACT_BOOK"));
    }

}
