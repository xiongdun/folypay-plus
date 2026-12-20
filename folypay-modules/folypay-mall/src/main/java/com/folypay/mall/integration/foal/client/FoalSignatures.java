package com.folypay.mall.integration.foal.client;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** FOAL 普通/OAuth 与入站 Channel 签名算法，保留旧系统原始报文格式。 */
public final class FoalSignatures {

    private FoalSignatures() {
    }

    /** clientId|timestamp|nonce|METHOD|path|clientSecret 的 HMAC-SHA256。 */
    public static String outbound(String clientId, String timestamp, String nonce,
                                  String method, String path, String clientSecret) {
        String raw = String.join("|", clientId, timestamp, nonce,
            method.toUpperCase(Locale.ROOT), path) + "|" + clientSecret;
        return hmac(raw, clientSecret);
    }

    /** channelCode\napiKey\ntimestamp\nnonce\nsha256(rawBody) 的 HMAC-SHA256。 */
    public static String inbound(String channelCode, String apiKey, String timestamp,
                                 String nonce, String rawBody, String secret) {
        String raw = channelCode + "\n" + apiKey + "\n" + timestamp + "\n"
            + (nonce == null ? "" : nonce) + "\n" + sha256(rawBody == null ? "" : rawBody);
        return hmac(raw, secret);
    }

    public static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    public static boolean constantTimeEquals(String left, String right) {
        if (left == null || right == null) {
            return false;
        }
        return MessageDigest.isEqual(left.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII),
            right.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
    }

    private static String hmac(String raw, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", exception);
        }
    }
}
