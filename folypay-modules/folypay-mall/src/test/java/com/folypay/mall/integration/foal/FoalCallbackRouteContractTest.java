package com.folypay.mall.integration.foal;

import com.folypay.mall.integration.foal.controller.FoalEventController;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** 核对实际处理方、Gateway 最小匿名路径与 StripPrefix 路由前缀。 */
class FoalCallbackRouteContractTest {

    @Test
    void onlyImplementedEventCallbackIsAnonymousAndNoLegacyDefaultLeaks() throws Exception {
        String gateway = Files.readString(repoFile("script/config/nacos/folypay-gateway.yml"));
        String mall = Files.readString(repoFile("script/config/nacos/folypay-mall.yml"));
        String whitelist = "- /mall/integration/foal/events";
        assertThat(gateway.lines().filter(line -> line.trim().equals(whitelist)).count()).isEqualTo(1);
        assertThat(gateway).contains("- Path=/mall/**", "- StripPrefix=1");
        assertThat(gateway).doesNotContain("/mall/integration/foal/channel", "/mall/integration/foal/events/**");
        assertThat(mall).contains("enabled: ${FOAL_ENABLED:false}",
            "new-orders-enabled: ${FOAL_NEW_ORDERS_ENABLED:false}",
            "base-url: ${FOAL_BASE_URL:}",
            "config-version: ${FOAL_CONFIG_VERSION:}",
            "vehicle-info: ${FOAL_VEHICLE_INFO_PATH:}",
            "zone-id: ${FOAL_RECONCILE_ZONE_ID:}");
        assertThat(mall).doesNotContain("test-open-api.foalcar.com", "foal_api_key_dev", "foal_sign_secret_dev_change_me");

        RequestMapping controllerMapping = FoalEventController.class.getAnnotation(RequestMapping.class);
        assertThat(controllerMapping.value()).containsExactly("/integration/foal");
        PostMapping eventMapping = FoalEventController.class.getDeclaredMethod("event",
            String.class, String.class, String.class, String.class, String.class, String.class, String.class,
            jakarta.servlet.http.HttpServletRequest.class).getAnnotation(PostMapping.class);
        assertThat(eventMapping.value()).containsExactly("/events");
    }

    private static Path repoFile(String relative) {
        Path current = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6; i++) {
            Path candidate = current.resolve(relative);
            if (Files.exists(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("Repository file not found: " + relative);
    }
}
