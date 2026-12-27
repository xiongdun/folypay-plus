package com.folypay.credit.service;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditOfferProperties;
import com.folypay.credit.domain.CreditApprovedOffer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.Duration;

/** 统一计算方案绝对时效和当前可执行状态，兼容没有时区元数据的历史方案。 */
@Component
@RequiredArgsConstructor
public class CreditOfferLifecycle {

    private final CreditOfferProperties properties;

    public Instant now() {
        return Instant.now();
    }

    public ZoneId businessZone() {
        return properties.zone();
    }

    /** 新方案使用配置时区；历史方案按升级前所使用的部署系统时区解释。 */
    public ZoneId zoneOf(CreditApprovedOffer offer) {
        if (offer != null && StringUtils.isNotBlank(offer.getValidUntilZone())) {
            return ZoneId.of(offer.getValidUntilZone());
        }
        return ZoneId.systemDefault();
    }

    public boolean isExpired(CreditApprovedOffer offer, Instant now) {
        LocalDateTime deadline = activeDeadline(offer);
        return deadline == null || !deadline.atZone(zoneOf(offer)).toInstant().isAfter(now);
    }

    public String effectiveStatus(CreditApprovedOffer offer, Instant now) {
        String status = offer == null ? null : offer.getStatus();
        if ("ACTIVE".equals(status) || "CONFIRMED".equals(status)) {
            return isExpired(offer, now) ? "EXPIRED" : status;
        }
        return status;
    }

    public boolean canRenew(CreditApprovedOffer offer, Instant now) {
        if (offer == null || !"EXPIRED".equals(effectiveStatus(offer, now))) {
            return false;
        }
        return "ACTIVE".equals(offer.getStatus()) || "CONFIRMED".equals(offer.getStatus())
            || "EXPIRED".equals(offer.getStatus());
    }

    public LocalDateTime confirmationDeadline(Instant now) {
        return LocalDateTime.ofInstant(now.plus(properties.confirmationValidity()), businessZone());
    }

    public Duration confirmationValidity() {
        return properties.confirmationValidity();
    }

    public LocalDateTime signingDeadline(Instant confirmedAt, LocalDateTime productExpireDate) {
        return signingDeadline(confirmedAt, productExpireDate, businessZone());
    }

    /** 签署期限始终与方案记录的时区一致，避免历史方案确认后被误按另一时区读取。 */
    public LocalDateTime signingDeadline(Instant confirmedAt, LocalDateTime productExpireDate, ZoneId offerZone) {
        LocalDateTime candidate = LocalDateTime.ofInstant(confirmedAt.plus(properties.signingValidity()), offerZone);
        return capToProductExpiry(candidate, productExpireDate, offerZone);
    }

    /** 产品到期时间沿用信贷原有系统时区解释，候选期限转换为同一绝对时刻后取较早值。 */
    public LocalDateTime capToProductExpiry(LocalDateTime candidate, LocalDateTime productExpireDate,
                                            ZoneId offerZone) {
        if (productExpireDate == null) {
            return candidate;
        }
        Instant productExpiry = productExpireDate.atZone(ZoneId.systemDefault()).toInstant();
        LocalDateTime inOfferZone = LocalDateTime.ofInstant(productExpiry, offerZone);
        return inOfferZone.isBefore(candidate) ? inOfferZone : candidate;
    }

    public OffsetDateTime absolute(LocalDateTime value, CreditApprovedOffer offer) {
        return value == null ? null : value.atZone(zoneOf(offer)).toOffsetDateTime();
    }

    public OffsetDateTime serverTime(Instant now) {
        return OffsetDateTime.ofInstant(now, businessZone());
    }

    public LocalDateTime activeDeadline(CreditApprovedOffer offer) {
        if (offer == null) {
            return null;
        }
        if ("CONFIRMED".equals(offer.getStatus()) && offer.getSignValidUntil() != null) {
            return offer.getSignValidUntil();
        }
        return offer.getValidUntil();
    }

    public OffsetDateTime currentDeadline(CreditApprovedOffer offer) {
        return absolute(activeDeadline(offer), offer);
    }

    public OffsetDateTime confirmationDeadlineOf(CreditApprovedOffer offer) {
        return absolute(offer == null ? null : offer.getValidUntil(), offer);
    }

    public OffsetDateTime signingDeadlineOf(CreditApprovedOffer offer) {
        return absolute(offer == null ? null : offer.getSignValidUntil(), offer);
    }
}
