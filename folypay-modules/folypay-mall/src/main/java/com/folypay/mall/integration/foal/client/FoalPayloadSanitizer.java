package com.folypay.mall.integration.foal.client;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.Locale;
import java.util.Set;

/** 持久化或审计前递归清除凭证并脱敏个人/车辆字段。 */
public final class FoalPayloadSanitizer {

    private static final Set<String> CLEAR = Set.of(
        "password", "passwd", "secret", "clientsecret", "accesstoken", "refreshtoken",
        "authorization", "token", "code", "sign", "signature");
    private static final Set<String> MASK = Set.of(
        "phone", "mobile", "contactphone", "email", "contactemail", "vin", "carvin",
        "username", "staffname", "contactname", "address", "contactaddress");

    private FoalPayloadSanitizer() {
    }

    public static JsonNode sanitize(JsonNode node) {
        if (node == null) {
            return null;
        }
        if (node.isObject()) {
            ObjectNode copy = tools.jackson.databind.node.JsonNodeFactory.instance.objectNode();
            node.properties().forEach(entry -> {
                String normalized = entry.getKey().replace("_", "").replace("-", "")
                    .toLowerCase(Locale.ROOT);
                if (CLEAR.contains(normalized)) {
                    copy.put(entry.getKey(), "[REDACTED]");
                } else if (MASK.contains(normalized) && entry.getValue().isValueNode()) {
                    copy.put(entry.getKey(), mask(entry.getValue().asText()));
                } else {
                    copy.set(entry.getKey(), sanitize(entry.getValue()));
                }
            });
            return copy;
        }
        if (node.isArray()) {
            ArrayNode copy = tools.jackson.databind.node.JsonNodeFactory.instance.arrayNode();
            node.forEach(item -> copy.add(sanitize(item)));
            return copy;
        }
        return node.deepCopy();
    }

    public static String mask(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        if (value.length() <= 4) {
            return "****";
        }
        return value.substring(0, 2) + "****" + value.substring(value.length() - 2);
    }
}
