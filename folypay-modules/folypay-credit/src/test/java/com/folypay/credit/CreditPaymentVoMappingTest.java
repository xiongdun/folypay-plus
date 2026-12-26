package com.folypay.credit;

import com.folypay.credit.domain.CreditPaymentAttempt;
import com.folypay.credit.domain.CreditPaymentEvent;
import com.folypay.credit.domain.vo.CreditPaymentAttemptVo;
import com.folypay.credit.domain.vo.CreditPaymentEventVo;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** 后管支付详情技术尝试与通知投影转换回归。 */
class CreditPaymentVoMappingTest {

    private final Converter converter = new Converter();

    @Test
    void convertsAttemptToSanitizedVo() {
        CreditPaymentAttempt attempt = new CreditPaymentAttempt();
        attempt.setAttemptId(11L);
        attempt.setPaymentOrderId(22L);
        attempt.setAttemptNo(1);
        attempt.setOperation("CREATE");
        attempt.setRequestNo("REQ-1");
        attempt.setRequestDigest("digest");
        attempt.setRequestPayloadRef("secret-ref");
        attempt.setResultStatus("CALL_SUCCEEDED");
        attempt.setChannelStatus("SUCCESS");
        attempt.setErrorMessage("none");
        attempt.setOccurredTime(LocalDateTime.of(2026, 12, 25, 10, 0));

        CreditPaymentAttemptVo vo = converter.convert(attempt, CreditPaymentAttemptVo.class);

        assertNotNull(vo);
        assertEquals(11L, vo.getAttemptId());
        assertEquals(22L, vo.getPaymentOrderId());
        assertEquals("CREATE", vo.getOperation());
        assertEquals("REQ-1", vo.getRequestNo());
        assertEquals("digest", vo.getRequestDigest());
        assertEquals("CALL_SUCCEEDED", vo.getResultStatus());
        assertEquals("SUCCESS", vo.getChannelStatus());
        assertEquals(LocalDateTime.of(2026, 12, 25, 10, 0), vo.getOccurredTime());
    }

    @Test
    void convertsEventToSanitizedVoWithoutRawPayload() {
        CreditPaymentEvent event = new CreditPaymentEvent();
        event.setEventPk(33L);
        event.setEventId("EVT-1");
        event.setPaymentOrderId(22L);
        event.setBusinessRequestNo("REQ-1");
        event.setPayloadData("raw-secret");
        event.setPayloadHash("hash");
        event.setVerifiedFlag("Y");
        event.setStatus("PROCESSED");
        event.setOwnership("NEW");

        CreditPaymentEventVo vo = converter.convert(event, CreditPaymentEventVo.class);

        assertNotNull(vo);
        assertEquals(33L, vo.getEventPk());
        assertEquals("EVT-1", vo.getEventId());
        assertEquals(22L, vo.getPaymentOrderId());
        assertEquals("REQ-1", vo.getBusinessRequestNo());
        assertEquals("hash", vo.getPayloadHash());
        assertEquals("Y", vo.getVerifiedFlag());
        assertEquals("PROCESSED", vo.getStatus());
        assertEquals("NEW", vo.getOwnership());
        assertNull(vo.getErrorMessage());
    }
}
