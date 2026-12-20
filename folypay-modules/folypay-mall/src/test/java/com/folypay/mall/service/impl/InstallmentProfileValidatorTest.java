package com.folypay.mall.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.domain.apply.BankInfo;
import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.ContactInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.DocumentInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InstallmentProfileValidatorTest {

    private final InstallmentProfileValidator validator = new InstallmentProfileValidator();

    @Test
    void validMexicanProfileNormalizesIdentifiers() {
        RemoteApplyMessage message = validMessage();

        validator.validate(message);

        assertEquals("+525512345678", message.getCustomerInfo().getMobile());
        assertEquals("XAXX010101HDFXXX01", message.getCustomerInfo().getCurp());
        assertEquals("002115016003269411", message.getBanks().getFirst().getClabe());
    }

    @Test
    void rejectsInvalidMobileCurpRfcAndIneWithFieldPaths() {
        assertFieldError("customerInfo.mobile", () -> validator.validate(withCustomer("+52123", null, null, null)));
        assertFieldError("customerInfo.curp", () -> validator.validate(withCustomer(null, "BAD", null, null)));
        assertFieldError("customerInfo.rfc", () -> validator.validate(withCustomer(null, null, "BAD", null)));
        assertFieldError("customerInfo.ine", () -> validator.validate(withCustomer(null, null, null, "BAD")));
    }

    @Test
    void rejectsClabeWithWrongLengthOrCheckDigit() {
        RemoteApplyMessage wrongLength = validMessage();
        wrongLength.getBanks().getFirst().setClabe("123");
        assertFieldError("banks[0].clabe", () -> validator.validate(wrongLength));

        RemoteApplyMessage wrongCheck = validMessage();
        wrongCheck.getBanks().getFirst().setClabe("002115016003269410");
        assertFieldError("banks[0].clabe", () -> validator.validate(wrongCheck));
    }

    @Test
    void requiresDistinctInformedPersonalReference() {
        RemoteApplyMessage message = validMessage();
        message.getContacts().getFirst().setInformed(false);
        assertFieldError("contacts[0].informed", () -> validator.validate(message));

        RemoteApplyMessage missing = validMessage();
        missing.setContacts(new ArrayList<>());
        assertFieldError("contacts", () -> validator.validate(missing));
    }

    @Test
    void requiresControlledFrontAndBackIneReferences() {
        RemoteApplyMessage remoteUrl = validMessage();
        remoteUrl.getDocuments().getFirst().setFileUrl("https://example.invalid/ine");
        assertFieldError("documents[0].fileUrl", () -> validator.validate(remoteUrl));

        RemoteApplyMessage missingBack = validMessage();
        missingBack.getDocuments().remove(1);
        assertFieldError("documents[INE_BACK].fileUrl", () -> validator.validate(missingBack));
    }

    @Test
    void requiresCompleteConsentEvidence() {
        RemoteApplyMessage message = validMessage();
        message.getConsents().getFirst().setEvidence("");
        assertFieldError("consents[0].evidence", () -> validator.validate(message));
    }

    private void assertFieldError(String field, Runnable call) {
        ServiceException error = assertThrows(ServiceException.class, call::run);
        assertTrue(error.getMessage().startsWith(field + ":"), error.getMessage());
    }

    private RemoteApplyMessage withCustomer(String mobile, String curp, String rfc, String ine) {
        RemoteApplyMessage message = validMessage();
        CustomerBasicInfo customer = message.getCustomerInfo();
        if (mobile != null) {
            customer.setMobile(mobile);
        }
        if (curp != null) {
            customer.setCurp(curp);
        }
        if (rfc != null) {
            customer.setRfc(rfc);
        }
        if (ine != null) {
            customer.setIne(ine);
        }
        return message;
    }

    private RemoteApplyMessage validMessage() {
        RemoteApplyMessage message = new RemoteApplyMessage();
        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setDocumentType("INE");
        customer.setDocumentNumber("123456789012345678");
        customer.setCustomerName("Juan Perez");
        customer.setMobile("+52 55 1234 5678");
        customer.setCurp("XAXX010101HDFXXX01");
        customer.setRfc("XAXX010101000");
        customer.setIne("123456789012345678");
        message.setCustomerInfo(customer);

        BankInfo bank = new BankInfo();
        bank.setClabe("002115016003269411");
        message.setBanks(new ArrayList<>(List.of(bank)));

        ContactInfo contact = new ContactInfo();
        contact.setContactRole("PERSONAL_REFERENCE");
        contact.setFirstName("Maria");
        contact.setMobile("+525587654321");
        contact.setInformed(true);
        message.setContacts(new ArrayList<>(List.of(contact)));

        message.setDocuments(new ArrayList<>(List.of(document("INE_FRONT"), document("INE_BACK"))));

        ConsentInfo consent = new ConsentInfo();
        consent.setConsentType("PRIVACY_NOTICE");
        consent.setNoticeVersion("2026-01");
        consent.setConsentMethod("EXPRESS_WRITTEN");
        consent.setConsentTime(LocalDateTime.now());
        consent.setEvidence("oss://consent/evidence");
        message.setConsents(new ArrayList<>(List.of(consent)));
        return message;
    }

    private DocumentInfo document(String type) {
        DocumentInfo document = new DocumentInfo();
        document.setDocType(type);
        document.setFileUrl("oss://customer/" + type);
        return document;
    }
}
