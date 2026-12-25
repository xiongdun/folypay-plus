package com.folypay.credit.core.payment;

import com.folypay.credit.config.properties.CreditPaymentProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 动态Mock开关开启时返回模拟成功，关闭时沿用 credit.payment.mock.result。 */
class MockPaymentChannelGatewayResultTest {

    private final CreditPaymentProperties properties = new CreditPaymentProperties();
    private final PaymentMockSwitch mockSwitch = mock(PaymentMockSwitch.class);

    @Test
    void dynamicSwitchReturnsSimulatedSuccess() {
        when(mockSwitch.enabled()).thenReturn(true);
        MockPaymentChannelGateway gateway = new MockPaymentChannelGateway(properties, mockSwitch);

        PaymentChannelResponse create = gateway.create(request());
        PaymentChannelResponse query = gateway.query(request());

        assertThat(create.getStatus()).isEqualTo("SUCCESS");
        assertThat(create.getReceivedAmount()).isEqualByComparingTo("2000.00");
        assertThat(create.getCurrency()).isEqualTo("MXN");
        assertThat(query.getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    void configuredResultIsUsedWhenDynamicSwitchIsOff() {
        when(mockSwitch.enabled()).thenReturn(false);
        properties.getMock().setResult("WAIT_PAY");
        MockPaymentChannelGateway gateway = new MockPaymentChannelGateway(properties, mockSwitch);

        assertThat(gateway.create(request()).getStatus()).isEqualTo("WAIT_PAY");
        properties.getMock().setResult("FAILED");
        assertThat(gateway.query(request()).getStatus()).isEqualTo("FAILED");
    }

    private PaymentChannelRequest request() {
        PaymentChannelRequest request = new PaymentChannelRequest();
        request.setProvider(MockPaymentChannelGateway.PROVIDER);
        request.setPaymentNo("P-TEST-1");
        request.setChannel("PAY_PAGE");
        request.setAmount(new BigDecimal("2000.00"));
        request.setCurrency("MXN");
        return request;
    }
}
