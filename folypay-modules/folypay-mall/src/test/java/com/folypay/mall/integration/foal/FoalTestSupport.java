package com.folypay.mall.integration.foal;

import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import tools.jackson.databind.json.JsonMapper;

/** 合成离线样本，不包含真实供应商地址或凭证。 */
public final class FoalTestSupport {

    private FoalTestSupport() {
    }

    public static FoalIntegrationProperties properties() {
        FoalIntegrationProperties properties = new FoalIntegrationProperties();
        properties.setEnabled(true);
        properties.setNewOrdersEnabled(true);
        properties.setConfigVersion("offline-release-a");
        properties.setEnvironment("test");
        properties.setBaseUrl("https://foal.sandbox.example");
        properties.setClientId("client-test");
        properties.setClientSecret("secret-test");
        properties.getOauth2().setClientId("oauth-client-test");
        properties.getOauth2().setClientSecret("oauth-secret-test");
        properties.getPaths().setProductList("/v1/product/list");
        properties.getPaths().setStoreList("/v1/store/list");
        properties.getPaths().setDistributorList("/v1/distributor/list");
        properties.getPaths().setStaffLogin("/v1/foal/staff/login");
        properties.getPaths().setCreateOrder("/v1/foal/order/create");
        properties.getPaths().setQueryOrder("/v1/foal/order/list");
        properties.getPaths().setDeliverOrder("/v1/foal/order/delivery");
        properties.getPaths().setVehicleInfo("/v1/foal/finance/moto/");
        properties.getPaths().setDailyStatistics("/v1/foal/statistics/daily");
        properties.getPaths().setOauthAuthorize("/v1/foal/oauth2/authorize");
        properties.getPaths().setOauthExchange("/v1/foal/oauth2/code/exchange");
        properties.getPaths().setContractNotify("/v1/foal/notify/contract");
        properties.getPaths().setDeliveryNotify("/v1/foal/notify/delivery");
        properties.getSync().setPageSize(2);
        properties.getSync().setMaxPages(10);
        properties.getCallback().setChannelCode("FOAL");
        properties.getCallback().setApiKey("callback-api-key-test");
        properties.getCallback().setSignSecret("callback-secret-test");
        properties.getReconcile().setZoneId("UTC");
        properties.getReconcile().setBatchSize(50);
        properties.getReconcile().setMaxRetryCount(3);
        return properties;
    }

    public static JsonMapper jsonMapper() {
        return JsonMapper.builder().build();
    }

    public static FoalModels.CreateOrderCommand createCommand() {
        return new FoalModels.CreateOrderCommand("REQ-CREATE-1", "MALL-ORDER-1", "SKU-1",
            "STORE-1", "STAFF-1", "Synthetic Customer", "+525500000000", null, 2, 1);
    }

    public static FoalModels.Order externalOrder(String requestId, int status) {
        return new FoalModels.Order("FOAL-ORDER-1", requestId, "CUSTOMER-1", status,
            "1M8GDM9AXKP042788", null);
    }
}
