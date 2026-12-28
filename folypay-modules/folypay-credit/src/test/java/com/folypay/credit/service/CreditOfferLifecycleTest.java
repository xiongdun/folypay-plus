package com.folypay.credit.service;

import com.folypay.credit.config.properties.CreditOfferProperties;
import com.folypay.credit.domain.CreditApprovedOffer;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreditOfferLifecycleTest {

    private final CreditOfferProperties properties = properties();
    private final CreditOfferLifecycle lifecycle = new CreditOfferLifecycle(properties);

    @Test
    void evaluatesNewOfferInItsRecordedBusinessZone() {
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setStatus("ACTIVE");
        offer.setValidUntil(LocalDateTime.of(2026, 12, 27, 12, 7));
        offer.setValidUntilZone("America/Mexico_City");
        Instant deadline = LocalDateTime.of(2026, 12, 27, 12, 7)
            .atZone(ZoneId.of("America/Mexico_City")).toInstant();

        assertEquals("ACTIVE", lifecycle.effectiveStatus(offer, deadline.minusSeconds(1)));
        assertEquals("EXPIRED", lifecycle.effectiveStatus(offer, deadline));
        assertFalse(lifecycle.canRenew(offer, deadline.minusSeconds(1)));
        assertTrue(lifecycle.canRenew(offer, deadline));
        assertEquals(ZoneId.of("America/Mexico_City"), lifecycle.zoneOf(offer));
        assertEquals(deadline, lifecycle.currentDeadline(offer).toInstant());
    }

    @Test
    void legacyOfferWithoutZoneKeepsDeploymentSystemTimeSemantics() {
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setStatus("ACTIVE");
        offer.setValidUntil(LocalDateTime.of(2026, 12, 27, 12, 7));
        Instant deadline = LocalDateTime.of(2026, 12, 27, 12, 7)
            .atZone(ZoneId.systemDefault()).toInstant();

        assertEquals(ZoneId.systemDefault(), lifecycle.zoneOf(offer));
        assertFalse(lifecycle.isExpired(offer, deadline.minusSeconds(1)));
        assertTrue(lifecycle.isExpired(offer, deadline));
    }

    @Test
    void confirmedOfferUsesIndependentSigningDeadline() {
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setStatus("CONFIRMED");
        offer.setValidUntil(LocalDateTime.of(2026, 12, 27, 12, 7));
        offer.setSignValidUntil(LocalDateTime.of(2026, 12, 27, 12, 37));
        offer.setValidUntilZone("America/Mexico_City");
        Instant confirmationDeadline = offer.getValidUntil().atZone(lifecycle.businessZone()).toInstant();
        Instant signingDeadline = offer.getSignValidUntil().atZone(lifecycle.businessZone()).toInstant();

        assertEquals("CONFIRMED", lifecycle.effectiveStatus(offer, confirmationDeadline.plusSeconds(1)));
        assertEquals("EXPIRED", lifecycle.effectiveStatus(offer, signingDeadline));
        assertEquals(signingDeadline, lifecycle.currentDeadline(offer).toInstant());
    }

    @Test
    void signingWindowStartsAtConfirmationAndIsCappedByProductExpiry() {
        Instant confirmedAt = Instant.parse("2026-12-27T18:06:00Z");
        LocalDateTime productExpiry = LocalDateTime.ofInstant(confirmedAt.plusSeconds(600), ZoneId.systemDefault());

        LocalDateTime deadline = lifecycle.signingDeadline(confirmedAt, productExpiry);

        assertEquals(confirmedAt.plusSeconds(600), deadline.atZone(lifecycle.businessZone()).toInstant());
    }

    private CreditOfferProperties properties() {
        CreditOfferProperties value = new CreditOfferProperties();
        value.setConfirmationValidityMinutes(30);
        value.setSigningValidityMinutes(30);
        value.setZoneId("America/Mexico_City");
        return value;
    }
}
