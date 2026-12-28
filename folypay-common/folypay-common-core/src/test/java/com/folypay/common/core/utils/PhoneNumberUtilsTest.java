package com.folypay.common.core.utils;

import com.folypay.common.core.exception.ServiceException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhoneNumberUtilsTest {

    @Test
    void normalizesMexicanNumbersToSameIdentity() {
        PhoneNumberUtils.PhoneIdentity local = PhoneNumberUtils.normalize("5121233333");
        PhoneNumberUtils.PhoneIdentity formatted = PhoneNumberUtils.normalize("+52 512 123 3333");
        PhoneNumberUtils.PhoneIdentity compact = PhoneNumberUtils.normalize("525121233333");

        assertEquals("525121233333", local.normalized());
        assertEquals("52", local.region());
        assertEquals(local, formatted);
        assertEquals(local, compact);
        assertEquals(64, local.hash().length());
        assertTrue(PhoneNumberUtils.matches(local.hash(), "5121233333"));
        assertFalse(PhoneNumberUtils.matches(local.hash(), "5121233334"));
        assertTrue(PhoneNumberUtils.lookupCandidates("5121233333").containsAll(
            java.util.List.of("5121233333", "525121233333", "+525121233333")));
    }

    @Test
    void keepsExistingChinaAndUsNumbersValid() {
        assertTrue(PhoneNumberUtils.isValid("15888888888"));
        assertTrue(PhoneNumberUtils.isValid("+86 138 0013 8000"));
        assertEquals("8613800138000", PhoneNumberUtils.normalize("+86 138 0013 8000").normalized());
        assertEquals("1", PhoneNumberUtils.normalize("+1 (415) 555-0100").region());
        assertEquals("14155550100", PhoneNumberUtils.normalize("14155550100").normalized());
    }

    @Test
    void rejectsBlankAndInvalidNumbers() {
        assertFalse(PhoneNumberUtils.isValid(" "));
        assertFalse(PhoneNumberUtils.isValid("abc"));
        assertFalse(PhoneNumberUtils.isValid("abc5121233333"));
        assertFalse(PhoneNumberUtils.isValid("+52abc5121233333"));
        assertFalse(PhoneNumberUtils.isValid("12345"));
        assertFalse(PhoneNumberUtils.matches("", "5121233333"));
        assertFalse(PhoneNumberUtils.matches("bad", "5121233333"));
        assertThrows(ServiceException.class, () -> PhoneNumberUtils.normalize("12345"));
    }
}
