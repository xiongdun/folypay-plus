package com.folypay.credit.core.payment;

import com.folypay.common.core.exception.ServiceException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 支付过程、渠道结论与 finalFlag 分离，终态禁止倒退。 */
class PaymentStateMachineTest {

    @Test
    void acceptanceAndProcessingAreNotFinalSuccess() {
        for (String status : List.of("CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING")) {
            assertEquals("NONE", PaymentStateMachine.channelResult(status));
            assertEquals("N", PaymentStateMachine.finalFlag(status));
            assertFalse(PaymentStateMachine.terminal(status));
        }
        for (String status : List.of("SUCCESS", "FAILED", "EXPIRED")) {
            assertEquals(status, PaymentStateMachine.channelResult(status));
            assertEquals("Y", PaymentStateMachine.finalFlag(status));
            assertTrue(PaymentStateMachine.terminal(status));
        }
    }

    @Test
    void unknownCanRecoverButTerminalStateNeverRegresses() {
        assertTrue(PaymentStateMachine.canTransition("UNKNOWN", "RECOVERING"));
        assertTrue(PaymentStateMachine.canTransition("UNKNOWN", "SUCCESS"));
        assertTrue(PaymentStateMachine.canTransition("WAIT_PAY", "EXPIRED"));
        assertFalse(PaymentStateMachine.canTransition("SUCCESS", "PROCESSING"));
        assertFalse(PaymentStateMachine.canTransition("SUCCESS", "FAILED"));
        assertFalse(PaymentStateMachine.canTransition("FAILED", "SUCCESS"));
        assertFalse(PaymentStateMachine.canTransition("EXPIRED", "WAIT_PAY"));
        assertTrue(PaymentStateMachine.canTransition("SUCCESS", "SUCCESS"));
        assertThrows(ServiceException.class, () -> PaymentStateMachine.requireTransition("SUCCESS", "PROCESSING"));
    }

    @Test
    void providerUnknownValueIsNotGuessedAsSuccessOrFailure() {
        assertEquals("UNKNOWN", PaymentStateMachine.normalizeProviderStatus("provider_specific_magic"));
        assertEquals("UNKNOWN", PaymentStateMachine.normalizeProviderStatus(null));
        assertEquals("WAIT_PAY", PaymentStateMachine.normalizeProviderStatus("pending_payment"));
        assertEquals("SUCCESS", PaymentStateMachine.normalizeProviderStatus("paid"));
        assertEquals("FAILED", PaymentStateMachine.normalizeProviderStatus("REJECTED"));
    }
}
