package com.folypay.mall.integration.foal.client;

import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** JDK HTTP 传输实现；连接与读取超时分别应用。 */
@Component
public class JdkFoalTransport implements FoalTransport {

    private final HttpClient httpClient;

    public JdkFoalTransport(FoalIntegrationProperties properties) {
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(properties.getConnectTimeout())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    }

    @Override
    public Response execute(java.net.URI uri, String method, Map<String, String> headers,
                            String body, Duration readTimeout) {
        HttpRequest.BodyPublisher publisher = body == null
            ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
            .timeout(readTimeout)
            .method(method, publisher);
        headers.forEach(builder::header);
        try {
            HttpResponse<String> response = httpClient.send(builder.build(),
                HttpResponse.BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body());
        } catch (java.net.http.HttpTimeoutException exception) {
            throw new TransportException("FOAL transport timeout", true, exception);
        } catch (IOException exception) {
            throw new TransportException("FOAL transport failure", false, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new TransportException("FOAL transport interrupted", true, exception);
        }
    }
}
