package com.folypay.mall.integration.foal.client;

import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** FOAL HTTP 协议客户端，不处理本地订单、库存或授信。 */
@Slf4j
@Component
public class FoalClient {

    private final FoalIntegrationProperties properties;
    private final FoalTransport transport;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final Supplier<String> nonceSupplier;

    @Autowired
    public FoalClient(FoalIntegrationProperties properties, FoalTransport transport, JsonMapper jsonMapper) {
        this(properties, transport, jsonMapper, Clock.systemUTC(),
            () -> UUID.randomUUID().toString().replace("-", ""));
    }

    public FoalClient(FoalIntegrationProperties properties, FoalTransport transport, JsonMapper jsonMapper,
                      Clock clock, Supplier<String> nonceSupplier) {
        this.properties = properties;
        this.transport = transport;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.nonceSupplier = nonceSupplier;
    }

    public FoalModels.Page<FoalModels.MasterData> masterData(String type, int page, int pageSize,
                                                             Instant from, Instant to) {
        String path = switch (type) {
            case "PRODUCT" -> properties.getPaths().getProductList();
            case "STORE" -> properties.getPaths().getStoreList();
            case "DISTRIBUTOR" -> properties.getPaths().getDistributorList();
            default -> throw new IllegalArgumentException("Unsupported FOAL master data type");
        };
        Map<String, Object> query = pageQuery(page, pageSize, from, to);
        JsonNode data = execute("SYNC_" + type, "GET", path, query, null, false, false, type);
        List<FoalModels.MasterData> items = new ArrayList<>();
        for (JsonNode item : resultArray(data)) {
            String externalId = firstText(item, "skuNo", "storeNo", "distributorNo", "id", "productNo");
            if (!StringUtils.hasText(externalId)) {
                throw invalidResponse("FOAL master data missing external id");
            }
            items.add(new FoalModels.MasterData(externalId, jsonMapper.writeValueAsString(item),
                firstText(item, "updateTime", "updatedAt", "modifyTime", "createTime")));
        }
        return page(data, page, items);
    }

    public FoalModels.Employee staffLogin(String username, String password) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", password);
        JsonNode data = execute("STAFF_LOGIN", "POST", properties.getPaths().getStaffLogin(),
            Map.of(), body, false, false, "employee");
        String token = firstText(data, "accessToken", "token");
        Instant expiresAt = instant(data.get("tokenExpiresAt"));
        if (expiresAt == null) {
            expiresAt = instant(data.get("expiresAt"));
        }
        if (StringUtils.hasText(token) && expiresAt != null && !expiresAt.isAfter(clock.instant())) {
            throw new FoalClientException(FoalClientException.Category.TOKEN_EXPIRED, "FOAL employee token expired");
        }
        List<FoalModels.Store> stores = new ArrayList<>();
        JsonNode storeNodes = data.get("stores");
        if (storeNodes != null && storeNodes.isArray()) {
            for (JsonNode store : storeNodes) {
                boolean enabled = (!store.has("enabled") || store.get("enabled").asBoolean())
                    && !"DISABLED".equals(firstText(store, "status"));
                stores.add(new FoalModels.Store(firstText(store, "storeNo", "id"),
                    firstText(store, "storeName", "name"), enabled));
            }
        }
        return new FoalModels.Employee(requiredText(data, "staffNo", "employeeNo"),
            firstText(data, "staffName", "employeeName"), stores, token, expiresAt);
    }

    public FoalModels.OAuthAuthorization oauthAuthorize(String callbackUrl, String state) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("callbackUrl", callbackUrl);
        body.put("targetApp", 1);
        body.put("state", state);
        JsonNode data = execute("OAUTH_AUTHORIZE", "POST", properties.getPaths().getOauthAuthorize(),
            Map.of(), body, true, false, "oauth");
        return new FoalModels.OAuthAuthorization(firstText(data, "requestId"), firstText(data, "redirectUri"));
    }

    public FoalModels.OAuthUser oauthExchange(String authorizationCode) {
        JsonNode data = execute("OAUTH_EXCHANGE", "POST", properties.getPaths().getOauthExchange(),
            Map.of(), Map.of("code", authorizationCode), true, false, "oauth");
        return new FoalModels.OAuthUser(requiredText(data, "userNo"), firstText(data, "nickname"),
            firstText(data, "phone"), firstText(data, "email"));
    }

    public FoalModels.Vehicle vehicle(String vin) {
        String path = properties.getPaths().getVehicleInfo() + encodePath(vin);
        JsonNode data = execute("VEHICLE_QUERY", "GET", path, Map.of(), null, false, false, "vehicle");
        return new FoalModels.Vehicle(firstText(data, "vin", "carVin"),
            firstText(data, "model", "skuNo", "modelNo"), firstText(data, "orderNo", "channelOrderNo"));
    }

    public FoalModels.Order createOrder(FoalModels.CreateOrderCommand command) {
        if (properties.isCreateOrderMock()) {
            String suffix = FoalSignatures.sha256(command.requestId()).substring(0, 20).toUpperCase();
            log.info("FOAL operation=CREATE_ORDER result=MOCK requestId={} configVersion={}",
                command.requestId(), properties.getConfigVersion());
            return new FoalModels.Order("MOCK-" + suffix, command.requestId(), "MOCK-CUSTOMER",
                0, null, clock.instant());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requestId", command.requestId());
        body.put("clientOrderNo", command.internalOrderNo());
        body.put("financialType", command.financialType());
        body.put("skuNo", command.skuNo());
        body.put("storeNo", command.storeNo());
        body.put("staffNo", command.staffNo());
        body.put("userName", command.customerName());
        body.put("contactPhone", command.contactPhone());
        body.put("contactEmail", command.contactEmail());
        body.put("carUsageType", command.carUsageType());
        body.put("orderMode", 1);
        body.put("areaPhoneCode", "52");
        JsonNode data = execute("CREATE_ORDER", "POST", properties.getPaths().getCreateOrder(),
            Map.of(), body, false, false, command.requestId());
        return order(data, command.requestId());
    }

    public FoalModels.Order queryOrder(String externalOrderNo, String requestId) {
        Map<String, Object> query = new LinkedHashMap<>();
        if (StringUtils.hasText(externalOrderNo)) {
            query.put("OrderNo", externalOrderNo);
        }
        if (StringUtils.hasText(requestId)) {
            query.put("RequestId", requestId);
        }
        JsonNode data = execute("QUERY_ORDER", "GET", properties.getPaths().getQueryOrder(),
            query, null, false, true, requestId == null ? externalOrderNo : requestId);
        JsonNode item = firstResult(data);
        return item == null || item.isMissingNode() ? null : order(item, requestId);
    }

    public FoalModels.Page<FoalModels.Order> orders(int page, int pageSize, Instant from, Instant to) {
        JsonNode data = execute("RECONCILE_ORDERS", "GET", properties.getPaths().getQueryOrder(),
            pageQuery(page, pageSize, from, to), null, false, true, "daily");
        List<FoalModels.Order> orders = new ArrayList<>();
        for (JsonNode item : resultArray(data)) {
            orders.add(order(item, firstText(item, "requestId", "clientRequestId")));
        }
        return page(data, page, orders);
    }

    public FoalModels.Order deliver(FoalModels.DeliveryCommand command) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requestId", command.deliveryRequestId());
        body.put("deliveryRequestId", command.deliveryRequestId());
        body.put("clientOrderNo", command.internalOrderNo());
        body.put("orderNo", command.externalOrderNo());
        body.put("staffNo", command.staffNo());
        body.put("userName", command.customerName());
        body.put("contactAddress", command.contactAddress());
        body.put("contactEmail", command.contactEmail());
        body.put("items", command.items());
        JsonNode data = execute("DELIVER_ORDER", "POST", properties.getPaths().getDeliverOrder(),
            Map.of(), body, false, false, command.deliveryRequestId());
        return order(data, command.deliveryRequestId());
    }

    public FoalModels.Statistics dailyStatistics(LocalDate businessDate, ZoneId zoneId) {
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("StatDate", businessDate.toString());
        query.put("UtcOffsetMinutes", zoneId.getRules().getOffset(businessDate.atStartOfDay()).getTotalSeconds() / 60);
        JsonNode data = execute("DAILY_STATISTICS", "GET", properties.getPaths().getDailyStatistics(),
            query, null, false, false, businessDate.toString());
        return new FoalModels.Statistics(firstLong(data, 0, "productCount", "products"),
            firstLong(data, 0, "orderCount", "orders"), firstLong(data, 0, "deliveryCount", "deliveries"));
    }

    public void notify(String eventType, String eventId, Object payload) {
        String path = "CONTRACT_SIGNED".equals(eventType)
            ? properties.getPaths().getContractNotify() : properties.getPaths().getDeliveryNotify();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eventType", eventType);
        body.put("eventId", eventId);
        body.put("timestamp", clock.millis());
        body.put("data", payload);
        execute("OUTBOUND_" + eventType, "POST", path, Map.of(), body, false, false, eventId);
    }

    /** 当前请求使用的签名头，供契约测试与协议适配复用。 */
    public Map<String, String> signatureHeaders(String method, String path, boolean oauth,
                                                String timestamp, String nonce) {
        String clientId = oauth ? properties.getOauth2().getClientId() : properties.getClientId();
        String secret = oauth ? properties.getOauth2().getClientSecret() : properties.getClientSecret();
        return signedHeaders(clientId, secret, method, path, timestamp, nonce);
    }

    private JsonNode execute(String operation, String method, String path, Map<String, Object> query,
                             Object body, boolean oauth, boolean querySuccessCodeOne, String auditKey) {
        requireEnabled();
        long started = System.nanoTime();
        String traceId = UUID.randomUUID().toString();
        String timestamp = String.valueOf(clock.millis());
        String nonce = nonceSupplier.get();
        String json = body == null ? null : jsonMapper.writeValueAsString(body);
        Map<String, String> headers = signatureHeaders(method, path, oauth, timestamp, nonce);
        headers.put("Content-Type", "application/json");
        headers.put("Accept", "application/json");
        headers.put("X-Trace-Id", traceId);
        try {
            FoalTransport.Response response = transport.execute(uri(path, query), method, headers, json,
                properties.getReadTimeout());
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new FoalClientException(FoalClientException.Category.TOKEN_EXPIRED,
                    "FOAL authentication expired", response.statusCode(), null);
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new FoalClientException(FoalClientException.Category.TRANSPORT,
                    "FOAL HTTP status " + response.statusCode(), response.statusCode(), null);
            }
            JsonNode root = jsonMapper.readTree(response.body() == null ? "" : response.body());
            if (root == null || !root.has("code")) {
                throw invalidResponse("FOAL response envelope missing code");
            }
            int code = root.get("code").asInt();
            if (code != 0 && !(querySuccessCodeOne && code == 1)) {
                FoalClientException.Category category = code == 401 || code == 403
                    ? FoalClientException.Category.TOKEN_EXPIRED : FoalClientException.Category.BUSINESS;
                throw new FoalClientException(category, "FOAL business response code " + code, code, null);
            }
            long cost = elapsedMs(started);
            log.info("FOAL operation={} traceId={} requestKey={} attempt=1 costMs={} result=SUCCESS configVersion={}",
                operation, traceId, auditKey, cost, properties.getConfigVersion());
            return root.get("data");
        } catch (FoalTransport.TransportException exception) {
            FoalClientException.Category category = exception.isTimeout()
                ? FoalClientException.Category.TIMEOUT : FoalClientException.Category.TRANSPORT;
            log.warn("FOAL operation={} traceId={} requestKey={} attempt=1 costMs={} result={} configVersion={}",
                operation, traceId, auditKey, elapsedMs(started), category, properties.getConfigVersion());
            throw new FoalClientException(category, "FOAL " + category + " failure", null, exception);
        } catch (FoalClientException exception) {
            log.warn("FOAL operation={} traceId={} requestKey={} attempt=1 costMs={} result={} configVersion={}",
                operation, traceId, auditKey, elapsedMs(started), exception.getCategory(), properties.getConfigVersion());
            throw exception;
        } catch (RuntimeException exception) {
            log.warn("FOAL operation={} traceId={} requestKey={} attempt=1 costMs={} result=INVALID_RESPONSE configVersion={}",
                operation, traceId, auditKey, elapsedMs(started), properties.getConfigVersion());
            throw invalidResponse("FOAL response could not be parsed");
        }
    }

    private void requireEnabled() {
        if (!properties.isEnabled()) {
            throw new IllegalStateException("FOAL channel is disabled");
        }
    }

    private Map<String, String> signedHeaders(String clientId, String secret, String method, String path,
                                              String timestamp, String nonce) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("X-Client-Id", clientId);
        headers.put("X-Timestamp", timestamp);
        headers.put("X-Nonce", nonce);
        headers.put("X-Signature", FoalSignatures.outbound(clientId, timestamp, nonce, method, path, secret));
        return headers;
    }

    private URI uri(String path, Map<String, Object> query) {
        StringBuilder value = new StringBuilder(properties.getBaseUrl().replaceAll("/+$", "")).append(path);
        if (!query.isEmpty()) {
            value.append('?');
            query.forEach((key, item) -> {
                if (item == null) {
                    return;
                }
                if (value.charAt(value.length() - 1) != '?') {
                    value.append('&');
                }
                value.append(encodePath(key)).append('=').append(encodePath(String.valueOf(item)));
            });
        }
        return URI.create(value.toString());
    }

    private FoalModels.Order order(JsonNode data, String requestId) {
        if (data == null || data.isNull()) {
            throw invalidResponse("FOAL order response missing data");
        }
        String externalOrderNo = requiredText(data, "orderNo", "channelOrderNo");
        Instant updated = instant(data.get("updateTime"));
        if (updated == null) {
            updated = instant(data.get("createTime"));
        }
        Integer status = data.has("orderStatus") ? data.get("orderStatus").asInt() : null;
        return new FoalModels.Order(externalOrderNo, firstText(data, "requestId", "clientRequestId") == null
            ? requestId : firstText(data, "requestId", "clientRequestId"),
            firstText(data, "customerNo", "userNo"), status, firstText(data, "vin", "carVin"), updated);
    }

    private static FoalClientException invalidResponse(String message) {
        return new FoalClientException(FoalClientException.Category.INVALID_RESPONSE, message);
    }

    private static Map<String, Object> pageQuery(int page, int pageSize, Instant from, Instant to) {
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("PageNum", page);
        query.put("PageSize", pageSize);
        if (from != null) {
            query.put("StartTime", from.toEpochMilli());
        }
        if (to != null) {
            query.put("EndTime", to.toEpochMilli());
        }
        return query;
    }

    private static JsonNode resultArray(JsonNode data) {
        if (data == null) {
            return jsonMissing();
        }
        for (String name : List.of("result", "items", "list", "records")) {
            JsonNode value = data.get(name);
            if (value != null && value.isArray()) {
                return value;
            }
        }
        return data.isArray() ? data : jsonMissing();
    }

    private static JsonNode firstResult(JsonNode data) {
        JsonNode items = resultArray(data);
        return items.isArray() && !items.isEmpty() ? items.get(0) : null;
    }

    private static <T> FoalModels.Page<T> page(JsonNode data, int requestedPage, List<T> items) {
        int totalPages = data == null ? requestedPage : (int) firstLong(data, requestedPage, "totalPage", "totalPages");
        long total = data == null ? items.size() : firstLong(data, items.size(), "totalNum", "total");
        int page = data == null ? requestedPage : (int) firstLong(data, requestedPage, "pageIndex", "pageNum", "page");
        return new FoalModels.Page<>(List.copyOf(items), page, totalPages, total);
    }

    private static String requiredText(JsonNode node, String... names) {
        String value = firstText(node, names);
        if (!StringUtils.hasText(value)) {
            throw invalidResponse("FOAL response missing " + names[0]);
        }
        return value;
    }

    private static String firstText(JsonNode node, String... names) {
        if (node == null) {
            return null;
        }
        for (String name : names) {
            JsonNode value = node.get(name);
            if (value != null && !value.isNull() && value.isValueNode()) {
                return value.asText();
            }
        }
        return null;
    }

    private static long firstLong(JsonNode node, long defaultValue, String... names) {
        if (node != null) {
            for (String name : names) {
                JsonNode value = node.get(name);
                if (value != null && value.isNumber()) {
                    return value.asLong();
                }
            }
        }
        return defaultValue;
    }

    private static Instant instant(JsonNode value) {
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isNumber()) {
            long number = value.asLong();
            return Instant.ofEpochMilli(Math.abs(number) < 100_000_000_000L ? number * 1000 : number);
        }
        try {
            return Instant.parse(value.asText());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static long elapsedMs(long started) {
        return (System.nanoTime() - started) / 1_000_000L;
    }

    private static String encodePath(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static JsonNode jsonMissing() {
        return tools.jackson.databind.node.MissingNode.getInstance();
    }
}
