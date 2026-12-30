package com.folypay.credit.core.contract;

import com.folypay.credit.api.domain.RemoteRepayScheduleVo;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApprovedOffer;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditCustomer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MexicanInstallmentContractRendererTest {

    private final MexicanInstallmentContractRenderer renderer = new MexicanInstallmentContractRenderer();
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void rendersDeterministicMexicanConsumerInstallmentContractWithSchedule() {
        CreditApply apply = apply();
        CreditApprovedOffer offer = offer(jsonMapper);
        CreditCustomer customer = new CreditCustomer();
        customer.setCustomerName("Sofía Hernández");
        customer.setCurp("HERS900101MDFRRL09");
        customer.setStreet("Av. Reforma 100");
        customer.setState("Ciudad de México");

        var first = renderer.render(apply, offer, contract(), customer, 2, jsonMapper);
        var second = renderer.render(apply, offer, contract(), customer, 2, jsonMapper);

        assertEquals(first.contentSha256(), second.contentSha256());
        assertEquals(64, first.contentSha256().length());
        assertTrue(first.htmlContent().contains("CONTRATO DE CRÉDITO AL CONSUMO A PLAZOS"));
        assertTrue(first.htmlContent().contains("Sofía Hernández"));
        assertTrue(first.htmlContent().contains("$3,499.00 MXN"));
        assertTrue(first.htmlContent().contains("12 meses"));
        assertTrue(first.htmlContent().contains("1,136.00"));
        assertTrue(first.htmlContent().contains("Declaración de lectura"));
    }

    @Test
    void escapesCustomerAndGoodsValuesBeforeEmbeddingThemInHtml() {
        CreditApply apply = apply();
        apply.setGoodsName("<script>alert(1)</script>");
        CreditCustomer customer = new CreditCustomer();
        customer.setCustomerName("Ana & <Cliente>");

        var document = renderer.render(apply, offer(jsonMapper), contract(), customer, 2, jsonMapper);

        assertFalse(document.htmlContent().contains("<script>alert(1)</script>"));
        assertTrue(document.htmlContent().contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(document.htmlContent().contains("Ana &amp; &lt;Cliente&gt;"));
    }

    private CreditApply apply() {
        CreditApply apply = new CreditApply();
        apply.setApplyNo("CA1");
        apply.setMallOrderNo("MP1");
        apply.setGoodsName("Scooter eléctrico");
        return apply;
    }

    private CreditContract contract() {
        CreditContract contract = new CreditContract();
        contract.setContractNo("CC1");
        return contract;
    }

    private CreditApprovedOffer offer(JsonMapper mapper) {
        RemoteRepayScheduleVo schedule = new RemoteRepayScheduleVo();
        schedule.setPeriod(1);
        schedule.setDueDate(LocalDateTime.of(2027, 1, 28, 0, 0));
        schedule.setPrincipal(new BigDecimal("950.00"));
        schedule.setInterest(new BigDecimal("150.00"));
        schedule.setFee(BigDecimal.ZERO);
        schedule.setTax(new BigDecimal("36.00"));
        schedule.setRemainAmount(new BigDecimal("1136.00"));
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setApprovedAmount(new BigDecimal("3499.00"));
        offer.setDownPaymentAmount(new BigDecimal("2000.00"));
        offer.setTerm(12);
        offer.setInterestRate(new BigDecimal("0.12"));
        offer.setCatRate(new BigDecimal("0.30"));
        offer.setFeeAmount(BigDecimal.ZERO);
        offer.setTaxAmount(new BigDecimal("36.00"));
        offer.setTotalAmount(new BigDecimal("5535.00"));
        offer.setCurrency("MXN");
        offer.setRepaymentPreviewJson(mapper.writeValueAsString(List.of(schedule)));
        return offer;
    }
}
