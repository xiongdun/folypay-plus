package com.folypay.resource.evidence;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.oss.factory.OssFactory;
import com.folypay.resource.store.StoreEvidenceAccess;
import com.folypay.resource.store.StoreEvidenceAccessStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 订单影像（证件、合同签名、车辆照片）短期授权与解密读取。
 * 权限和订单归属由调用方授权后签发；授权 key 绑定订单与具体引用，明文仅在内存中存在。
 */
@Service
public class OrderEvidenceFileService {

    private static final Duration ACCESS_URL_TTL = Duration.ofMinutes(5);
    private static final int ACCESS_KEY_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern CREDIT_REF = Pattern.compile(
        "^oss://credit/(identity|contract)/(\\d+)/([A-Za-z0-9_-]+)/([A-Za-z0-9._-]+\\.enc)$");

    @Value("${resource.installment-file.encryption-key:}")
    private String installmentEncryptionKey;

    @Value("${resource.store-file.encryption-key:}")
    private String storeEncryptionKey;

    @Value("${integration.public-gateway-base-url:}")
    private String publicGatewayBaseUrl;

    private final StoreEvidenceAccessStore accessStore;

    public OrderEvidenceFileService(StoreEvidenceAccessStore accessStore) {
        this.accessStore = accessStore;
    }

    /** 校验引用形态属于该订单后签发五分钟预览地址，拒绝模拟占位与任意对象地址。 */
    public String createPreviewUrl(String mallOrderNo, String resourceRef) {
        EvidenceScope scope = resolveScope(mallOrderNo, resourceRef);
        if (scope == null) {
            throw new ServiceException("影像引用不属于当前订单或类型不支持");
        }
        byte[] random = new byte[ACCESS_KEY_BYTES];
        SECURE_RANDOM.nextBytes(random);
        String accessKey = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        StoreEvidenceAccess access = new StoreEvidenceAccess();
        access.setOrderNo(mallOrderNo);
        access.setResourceRef(resourceRef);
        try {
            accessStore.save(accessKey, access, ACCESS_URL_TTL);
        } catch (RuntimeException exception) {
            throw new ServiceException("影像访问授权创建失败");
        }
        String base = StringUtils.isBlank(publicGatewayBaseUrl) ? "" : publicGatewayBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/resource/order-evidence/files/content?mallOrderNo="
            + URLEncoder.encode(mallOrderNo, StandardCharsets.UTF_8) + "&key=" + accessKey;
    }

    /** 按短期访问 key 校验订单归属、选择对应密钥解密并返回图片内容。 */
    public OrderEvidenceContent readAuthorizedContent(String mallOrderNo, String accessKey) {
        if (StringUtils.isBlank(mallOrderNo) || StringUtils.isBlank(accessKey) || accessKey.length() > 128) {
            throw new ServiceException("影像访问授权无效或已过期");
        }
        StoreEvidenceAccess access;
        try {
            access = accessStore.get(accessKey);
        } catch (RuntimeException exception) {
            throw new ServiceException("影像访问授权校验失败");
        }
        if (access == null || !mallOrderNo.equals(access.getOrderNo())
            || StringUtils.isBlank(access.getResourceRef())) {
            throw new ServiceException("影像访问授权无效或已过期");
        }
        EvidenceScope scope = resolveScope(mallOrderNo, access.getResourceRef());
        if (scope == null) {
            throw new ServiceException("影像访问授权无效或已过期");
        }
        String encryptionKey = scope == EvidenceScope.CREDIT ? installmentEncryptionKey : storeEncryptionKey;
        if (StringUtils.isBlank(encryptionKey)) {
            throw new ServiceException("影像解密密钥未配置");
        }
        byte[] content;
        try {
            byte[] encrypted = load(access.getResourceRef().substring("oss://".length()));
            String base64 = EncryptUtils.decryptByAes(new String(encrypted, StandardCharsets.UTF_8), encryptionKey);
            content = Base64.getDecoder().decode(base64);
        } catch (RuntimeException exception) {
            throw new ServiceException("影像读取或解密失败");
        }
        String contentType = imageContentType(content);
        if (contentType == null) {
            throw new ServiceException("影像内容不合法");
        }
        return new OrderEvidenceContent(content, contentType);
    }

    private EvidenceScope resolveScope(String mallOrderNo, String resourceRef) {
        if (StringUtils.isBlank(mallOrderNo) || StringUtils.isBlank(resourceRef) || resourceRef.contains("..")) {
            return null;
        }
        String storePrefix = "oss://store/evidence/" + mallOrderNo + "/";
        if (resourceRef.startsWith(storePrefix) && resourceRef.length() > storePrefix.length()
            && !resourceRef.contains(" ")) {
            return EvidenceScope.STORE;
        }
        Matcher matcher = CREDIT_REF.matcher(resourceRef);
        if (matcher.matches() && mallOrderNo.equals(matcher.group(3))) {
            return EvidenceScope.CREDIT;
        }
        return null;
    }

    private String imageContentType(byte[] content) {
        if (content.length >= 8) {
            byte[] png = new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
            boolean matched = true;
            for (int i = 0; i < png.length; i++) matched &= content[i] == png[i];
            if (matched) return "image/png";
        }
        if (content.length >= 3 && (content[0] & 0xff) == 0xff
            && (content[1] & 0xff) == 0xd8 && (content[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        return null;
    }

    /** 独立读取点便于离线验证仅解密授权内容。 */
    protected byte[] load(String objectKey) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        OssFactory.instance().download(objectKey, output);
        return output.toByteArray();
    }

    private enum EvidenceScope {
        STORE, CREDIT
    }

    /** 一次请求内使用的解密影像，不写入缓存或日志。 */
    public record OrderEvidenceContent(byte[] content, String contentType) {
    }
}
