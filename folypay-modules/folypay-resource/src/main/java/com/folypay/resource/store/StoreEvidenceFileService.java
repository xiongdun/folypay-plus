package com.folypay.resource.store;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.oss.factory.OssFactory;
import com.folypay.common.oss.model.Options;
import com.folypay.mall.api.RemoteStoreEmployeeService;
import com.folypay.mall.api.domain.store.RemoteStoreUploadSessionVo;
import com.folypay.resource.api.RemoteStoreFileService;
import com.folypay.resource.api.domain.store.RemoteStoreEvidenceFile;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Set;

/** 公开门店影像专用加密存储和短期访问，不继承后台 OSS 权限。 */
@Service
public class StoreEvidenceFileService implements RemoteStoreFileService {
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final Set<String> TYPES = Set.of("VIN", "STAMP", "FRONT", "REAR", "LEFT", "RIGHT");
    private static final Duration ACCESS_URL_TTL = Duration.ofMinutes(5);
    private static final int ACCESS_KEY_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @DubboReference
    private RemoteStoreEmployeeService remoteStoreEmployeeService;

    @Value("${resource.store-file.encryption-key:}")
    private String encryptionKey;

    @Value("${integration.public-gateway-base-url:}")
    private String publicGatewayBaseUrl;

    private final StoreEvidenceAccessStore accessStore;

    public StoreEvidenceFileService(StoreEvidenceAccessStore accessStore) {
        this.accessStore = accessStore;
    }

    public RemoteStoreEvidenceFile upload(MultipartFile file, String uploadSession, String orderNo, String evidenceType) {
        RemoteStoreUploadSessionVo session = remoteStoreEmployeeService.validateUploadSession(
            uploadSession, orderNo, "FILE_UPLOAD");
        if (session == null || !session.isValid()) {
            throw new ServiceException("上传会话无效或不具备该订单上传权限");
        }
        if (file == null || file.isEmpty() || file.getSize() > MAX_SIZE || !TYPES.contains(evidenceType)) {
            throw new ServiceException("影像文件或证据类型不合法");
        }
        if (StringUtils.isBlank(encryptionKey)) {
            throw new ServiceException("未配置门店影像加密密钥");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (Exception exception) {
            throw new ServiceException("影像读取失败");
        }
        if (!isImage(content)) {
            throw new ServiceException("仅支持真实JPEG或PNG影像");
        }
        String key = "store/evidence/" + orderNo + "/" + evidenceType + "/" + IdUtil.fastSimpleUUID() + ".enc";
        store(key, encrypt(content));
        RemoteStoreEvidenceFile result = new RemoteStoreEvidenceFile();
        result.setResourceRef("oss://" + key);
        result.setSha256(DigestUtil.sha256Hex(content));
        result.setEvidenceType(evidenceType);
        result.setSize(file.getSize());
        return result;
    }

    @Override
    public String createTemporaryUrl(String uploadSession, String orderNo, String resourceRef) {
        RemoteStoreUploadSessionVo session = remoteStoreEmployeeService.validateUploadSession(
            uploadSession, orderNo, "FILE_READ");
        String prefix = "oss://store/evidence/" + orderNo + "/";
        if (session == null || !session.isValid() || StringUtils.isBlank(resourceRef)
            || !resourceRef.startsWith(prefix) || resourceRef.contains("..")) {
            throw new ServiceException("影像访问会话或资源归属无效");
        }
        return createControlledContentUrl(orderNo, resourceRef);
    }

    /** 门店 PC 逐请求校验员工、门店和订单归属后签发五分钟受控内容 URL。 */
    public String createWorkbenchTemporaryUrl(Long employeeId, Long storeId, String orderNo, String resourceRef) {
        String prefix = "oss://store/evidence/" + orderNo + "/";
        if (employeeId == null || storeId == null || StringUtils.isBlank(resourceRef)
            || !resourceRef.startsWith(prefix) || resourceRef.contains("..")
            || !remoteStoreEmployeeService.validateWorkbenchFileAccess(employeeId, storeId, orderNo, resourceRef)) {
            throw new ServiceException("门店影像访问权限或资源归属无效");
        }
        return createControlledContentUrl(orderNo, resourceRef);
    }

    /** 按短期访问 key 校验订单归属并返回解密后的影像字节，授权无效或过期即拒绝。 */
    public StoreEvidenceContent readAuthorizedContent(String orderNo, String accessKey) {
        if (StringUtils.isBlank(orderNo) || StringUtils.isBlank(accessKey) || accessKey.length() > 128) {
            throw new ServiceException("影像访问授权无效或已过期");
        }
        StoreEvidenceAccess access;
        try {
            access = accessStore.get(accessKey);
        } catch (RuntimeException exception) {
            throw new ServiceException("影像访问授权校验失败");
        }
        String prefix = "oss://store/evidence/" + orderNo + "/";
        if (access == null || !orderNo.equals(access.getOrderNo()) || StringUtils.isBlank(access.getResourceRef())
            || !access.getResourceRef().startsWith(prefix) || access.getResourceRef().contains("..")) {
            throw new ServiceException("影像访问授权无效或已过期");
        }
        if (StringUtils.isBlank(encryptionKey)) {
            throw new ServiceException("未配置门店影像加密密钥");
        }
        byte[] content;
        try {
            byte[] encrypted = load(access.getResourceRef().substring("oss://".length()));
            String base64 = EncryptUtils.decryptByAes(new String(encrypted, StandardCharsets.UTF_8), encryptionKey);
            content = Base64.getDecoder().decode(base64);
        } catch (RuntimeException exception) {
            throw new ServiceException("门店影像读取或解密失败");
        }
        String contentType = imageContentType(content);
        if (contentType == null) {
            throw new ServiceException("门店影像内容不合法");
        }
        return new StoreEvidenceContent(content, contentType);
    }

    private String createControlledContentUrl(String orderNo, String resourceRef) {
        byte[] random = new byte[ACCESS_KEY_BYTES];
        SECURE_RANDOM.nextBytes(random);
        String accessKey = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        StoreEvidenceAccess access = new StoreEvidenceAccess();
        access.setOrderNo(orderNo);
        access.setResourceRef(resourceRef);
        try {
            accessStore.save(accessKey, access, ACCESS_URL_TTL);
        } catch (RuntimeException exception) {
            throw new ServiceException("门店影像访问授权创建失败");
        }
        String base = StringUtils.isBlank(publicGatewayBaseUrl) ? "" : publicGatewayBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/resource/store/upload/files/content?mallOrderNo="
            + URLEncoder.encode(orderNo, StandardCharsets.UTF_8) + "&key=" + accessKey;
    }

    /** 独立存储点便于离线验证只保存密文。 */
    protected void store(String key, byte[] encrypted) {
        OssFactory.instance().upload(key, encrypted, Options.builder().setContentType("application/octet-stream"));
    }

    /** 独立读取点便于离线验证仅解密授权内容。 */
    protected byte[] load(String key) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        OssFactory.instance().download(key, output);
        return output.toByteArray();
    }

    private byte[] encrypt(byte[] content) {
        try {
            String base64 = Base64.getEncoder().encodeToString(content);
            return EncryptUtils.encryptByAesHex(base64, encryptionKey).getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException exception) {
            throw new ServiceException("门店影像加密配置或处理失败");
        }
    }

    private boolean isImage(byte[] content) {
        return imageContentType(content) != null;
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

    /** 一次请求内使用的解密影像，不写入缓存或日志。 */
    public record StoreEvidenceContent(byte[] content, String contentType) {
    }
}
