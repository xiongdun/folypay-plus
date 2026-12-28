package com.folypay.mall.store;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.store.service.StorePhoneNormalizer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StorePhoneNormalizerTest {
    @Test
    void normalizesMexicanLocalAndInternationalNumbersToSameHash() {
        StorePhoneNormalizer.PhoneIdentity local = StorePhoneNormalizer.normalize("55 1234 5678");
        StorePhoneNormalizer.PhoneIdentity prefixed = StorePhoneNormalizer.normalize("+52 55 1234 5678");
        StorePhoneNormalizer.PhoneIdentity compact = StorePhoneNormalizer.normalize("525512345678");

        assertEquals("525512345678", local.normalized());
        assertEquals("52", local.region());
        assertEquals(prefixed, local);
        assertEquals(local, compact);
        assertEquals(64, local.hash().length());
        assertTrue(StorePhoneNormalizer.matches(local.hash(), "5512345678"));
        assertFalse(StorePhoneNormalizer.matches(local.hash(), "5512345679"));
    }

    @Test
    void recognizesUsAndChinaRegionsAndRejectsInvalidInput() {
        assertEquals("1", StorePhoneNormalizer.normalize("+1 (415) 555-0100").region());
        assertEquals("14155550100", StorePhoneNormalizer.normalize("14155550100").normalized());
        assertEquals("86", StorePhoneNormalizer.normalize("+86 138 0013 8000").region());

        assertThrows(ServiceException.class, () -> StorePhoneNormalizer.normalize(" "));
        assertThrows(ServiceException.class, () -> StorePhoneNormalizer.normalize("abc"));
        assertThrows(ServiceException.class, () -> StorePhoneNormalizer.normalize("abc5121233333"));
        assertThrows(ServiceException.class, () -> StorePhoneNormalizer.normalize("12345"));
        assertFalse(StorePhoneNormalizer.matches("", "5512345678"));
        assertFalse(StorePhoneNormalizer.matches("bad", "5512345678"));
    }
}
