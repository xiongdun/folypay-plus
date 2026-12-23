package com.folypay.mall.integration.foal;

import com.folypay.mall.integration.foal.client.FoalClient;
import com.folypay.mall.integration.foal.client.FoalClientException;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.client.FoalTransport;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(OutputCaptureExtension.class)
class FoalClientContractTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void legacySignatureRawTextMatchesSyntheticSupplierSample() {
        FoalClient client = client(new RecordingTransport());
        Map<String, String> headers = client.signatureHeaders("get", "/v1/foal/finance/moto/1M8GDM9AXKP042788",
            false, "1767225600000", "nonce001");
        assertThat(headers.get("X-Signature"))
            .isEqualTo("3ef3534cb606b92e05e824935b4962aff72420726a82614f5ebc17e783e7873c");
        assertThat(headers.get("X-Client-Id")).isEqualTo("client-test");
    }

    @Test
    void oauthUsesIndependentCredentialsAndSignedBodyStaysOffUrl() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(new FoalTransport.Response(200,
            "{\"code\":0,\"data\":{\"userNo\":\"U-1\",\"nickname\":\"Synthetic\",\"phone\":\"+525500000000\"}}"));
        FoalModels.OAuthUser user = client(transport).oauthExchange("one-time-code-test");
        assertThat(user.userNo()).isEqualTo("U-1");
        assertThat(transport.requests.getFirst().uri.toString()).doesNotContain("one-time-code-test");
        assertThat(transport.requests.getFirst().headers.get("X-Client-Id")).isEqualTo("oauth-client-test");
        assertThat(transport.requests.getFirst().body).contains("one-time-code-test");
    }

    @Test
    void expiredEmployeeTokenAndHttpAuthenticationFailureAreExplicit() {
        RecordingTransport expired = new RecordingTransport();
        expired.responses.add(new FoalTransport.Response(200,
            "{\"code\":0,\"data\":{\"staffNo\":\"S-1\",\"accessToken\":\"sensitive-token\","
                + "\"tokenExpiresAt\":\"2025-12-31T23:59:59Z\",\"stores\":[]}}"));
        assertThatThrownBy(() -> client(expired).staffLogin("synthetic-user", "synthetic-password"))
            .isInstanceOfSatisfying(FoalClientException.class, exception ->
                assertThat(exception.getCategory()).isEqualTo(FoalClientException.Category.TOKEN_EXPIRED));

        RecordingTransport unauthorized = new RecordingTransport();
        unauthorized.responses.add(new FoalTransport.Response(401, "sensitive upstream body"));
        assertThatThrownBy(() -> client(unauthorized).staffLogin("synthetic-user", "synthetic-password"))
            .isInstanceOfSatisfying(FoalClientException.class, exception ->
                    assertThat(exception.getCategory()).isEqualTo(FoalClientException.Category.TOKEN_EXPIRED));
    }

    @Test
    void staffLoginWithoutUsableTokenOrFutureExpiryIsRejected() {
        RecordingTransport missingToken = new RecordingTransport();
        missingToken.responses.add(new FoalTransport.Response(200,
            "{\"code\":0,\"data\":{\"staffNo\":\"S-1\",\"tokenExpiresAt\":\"2026-01-01T00:10:00Z\",\"stores\":[]}}"));
        assertThatThrownBy(() -> client(missingToken).staffLogin("synthetic-user", "synthetic-password"))
            .isInstanceOfSatisfying(FoalClientException.class, exception ->
                assertThat(exception.getCategory()).isEqualTo(FoalClientException.Category.TOKEN_EXPIRED));

        RecordingTransport missingExpiry = new RecordingTransport();
        missingExpiry.responses.add(new FoalTransport.Response(200,
            "{\"code\":0,\"data\":{\"staffNo\":\"S-1\",\"accessToken\":\"sensitive-token\",\"stores\":[]}}"));
        assertThatThrownBy(() -> client(missingExpiry).staffLogin("synthetic-user", "synthetic-password"))
            .isInstanceOfSatisfying(FoalClientException.class, exception ->
                assertThat(exception.getCategory()).isEqualTo(FoalClientException.Category.TOKEN_EXPIRED));
    }

    @Test
    void timeoutAndLogsNeverExposePasswordTokenVinOrPayload(CapturedOutput output) {
        RecordingTransport transport = new RecordingTransport();
        transport.failures.add(new FoalTransport.TransportException("timeout", true, null));
        FoalClient client = client(transport);
        assertThatThrownBy(() -> client.staffLogin("synthetic-user", "synthetic-password"))
            .isInstanceOfSatisfying(FoalClientException.class, exception ->
                assertThat(exception.getCategory()).isEqualTo(FoalClientException.Category.TIMEOUT));

        RecordingTransport vehicleTimeout = new RecordingTransport();
        vehicleTimeout.failures.add(new FoalTransport.TransportException("timeout", true, null));
        assertThatThrownBy(() -> client(vehicleTimeout).vehicle("1M8GDM9AXKP042788"))
            .isInstanceOf(FoalClientException.class);
        assertThat(output.toString()).doesNotContain("synthetic-password", "sensitive-token",
            "1M8GDM9AXKP042788", "secret-test", "synthetic-user");
        assertThat(output.toString()).contains("STAFF_LOGIN", "TIMEOUT", "VEHICLE_QUERY");
    }

    @Test
    void readTimeoutIsPassedToTransportAndVehicleIsReadOnly() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(new FoalTransport.Response(200,
            "{\"code\":0,\"data\":{\"vin\":\"1M8GDM9AXKP042788\",\"orderNo\":\"FOAL-ORDER-1\"}}"));
        FoalModels.Vehicle vehicle = client(transport).vehicle("1M8GDM9AXKP042788");
        assertThat(vehicle.orderNo()).isEqualTo("FOAL-ORDER-1");
        assertThat(transport.requests.getFirst().method).isEqualTo("GET");
        assertThat(transport.requests.getFirst().readTimeout)
            .isEqualTo(FoalTestSupport.properties().getReadTimeout());
        assertThat(transport.requests).hasSize(1);
    }

    private static FoalClient client(FoalTransport transport) {
        return new FoalClient(FoalTestSupport.properties(), transport, FoalTestSupport.jsonMapper(),
            CLOCK, () -> "nonce001");
    }

    static class RecordingTransport implements FoalTransport {
        final Deque<Response> responses = new ArrayDeque<>();
        final Deque<RuntimeException> failures = new ArrayDeque<>();
        final List<Request> requests = new ArrayList<>();

        @Override
        public Response execute(URI uri, String method, Map<String, String> headers, String body,
                                java.time.Duration readTimeout) {
            requests.add(new Request(uri, method, Map.copyOf(headers), body, readTimeout));
            if (!failures.isEmpty()) {
                throw failures.removeFirst();
            }
            if (responses.isEmpty()) {
                throw new AssertionError("No synthetic response queued");
            }
            return responses.removeFirst();
        }
    }

    record Request(URI uri, String method, Map<String, String> headers, String body,
                   java.time.Duration readTimeout) {
    }
}
