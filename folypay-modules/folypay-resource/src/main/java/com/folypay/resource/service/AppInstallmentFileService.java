package com.folypay.resource.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.oss.factory.OssFactory;
import com.folypay.common.oss.model.Options;
import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.mall.api.RemoteMallService;
import com.folypay.mall.api.domain.RemoteInstallmentFileOwnershipVo;
import com.folypay.resource.api.domain.RemoteInstallmentFile;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Set;

/** 客户分期影像受控上传，归属、格式、大小和加密均通过后写common-oss。 */
@Service
public class AppInstallmentFileService {

    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final Set<String> TYPES = Set.of(
        "DOCUMENT_FRONT", "DOCUMENT_BACK", "LIVENESS", "FACE", "SIGNATURE",
        "INCOME_DOCUMENT", "IDENTITY_DOCUMENT", "ADDRESS_DOCUMENT", "EMPLOYMENT_DOCUMENT", "OTHER_SUPPLEMENT");
    private static final Set<String> SUPPLEMENT_TYPES = Set.of(
        "INCOME_DOCUMENT", "IDENTITY_DOCUMENT", "ADDRESS_DOCUMENT", "EMPLOYMENT_DOCUMENT", "OTHER_SUPPLEMENT");
    private static final Set<String> PENDING_DRAFT_TYPES = Set.of("DOCUMENT_FRONT", "DOCUMENT_BACK");
    private static final Set<String> STORE_EVIDENCE_TYPES = Set.of("STAMP", "FRONT", "REAR", "LEFT", "RIGHT");
    private static final Map<String, String> AREA_BY_TYPE = Map.of(
        "SIGNATURE", "contract",
        "INCOME_DOCUMENT", "supplement",
        "IDENTITY_DOCUMENT", "supplement",
        "ADDRESS_DOCUMENT", "supplement",
        "EMPLOYMENT_DOCUMENT", "supplement",
        "OTHER_SUPPLEMENT", "supplement");

    @DubboReference
    private RemoteCreditService remoteCreditService;

    @DubboReference
    private RemoteMallService remoteMallService;

    @Value("${resource.installment-file.encryption-key:}")
    private String encryptionKey;

    @Value("${resource.store-file.encryption-key:}")
    private String storeEncryptionKey;

    /** 上传加密影像并返回受控引用，不保存或返回永久URL。 */
    public RemoteInstallmentFile upload(MultipartFile file, String mallOrderNo, Long customerId,
                                        String evidenceType, String documentHash) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("影像文件不能为空");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new ServiceException("影像文件不能超过5MB");
        }
        if (StringUtils.isBlank(mallOrderNo)) {
            throw new ServiceException("订单编号不能为空");
        }
        if (customerId == null) {
            throw new ServiceException("客户登录状态无效");
        }
        if (!(TYPES.contains(evidenceType) || STORE_EVIDENCE_TYPES.contains(evidenceType))) {
            throw new ServiceException("证据类型不合法");
        }
        if (STORE_EVIDENCE_TYPES.contains(evidenceType)) {
            return uploadStoreEvidence(file, mallOrderNo, customerId, evidenceType);
        }
        RemoteCreditJourneyVo journey = remoteCreditService.getInstallmentJourney(mallOrderNo, customerId);
        Long storageCustomerId;
        if (journey == null) {
            storageCustomerId = pendingDraftOwnerId(mallOrderNo, customerId, evidenceType);
        } else {
            if (!customerId.equals(journey.getCustomerId())
                || !mallOrderNo.equals(journey.getMallOrderNo())) {
                throw new ServiceException("商城订单或客户归属不匹配");
            }
            if (SUPPLEMENT_TYPES.contains(evidenceType)
                && (journey.getRequiredSupplements() == null || journey.getRequiredSupplements().isEmpty())) {
                throw new ServiceException("当前订单没有待提交的风险补件");
            }
            storageCustomerId = journey.getCreditCustomerId() != null ? journey.getCreditCustomerId() : customerId;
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
        if (StringUtils.isBlank(encryptionKey)) {
            throw new ServiceException("未配置客户影像加密密钥");
        }
        String evidenceSha256 = DigestUtil.sha256Hex(content);
        String actualDocumentHash = StringUtils.isNotBlank(documentHash) ? documentHash
            : DigestUtil.sha256Hex(mallOrderNo + "|" + storageCustomerId + "|" + evidenceSha256);
        if (!actualDocumentHash.matches("(?i)[0-9a-f]{64}")) {
            throw new ServiceException("证件指纹必须为SHA-256");
        }
        String area = AREA_BY_TYPE.getOrDefault(evidenceType, "identity");
        String key = "credit/" + area + "/" + storageCustomerId + "/" + mallOrderNo + "/"
            + IdUtil.fastSimpleUUID() + ".enc";
        store(key, encrypt(content));
        RemoteInstallmentFile result = new RemoteInstallmentFile();
        result.setEvidenceResourceRef("oss://" + key);
        result.setEvidenceSha256(evidenceSha256);
        result.setDocumentHash(actualDocumentHash);
        result.setEvidenceType(evidenceType);
        result.setSize(file.getSize());
        return result;
    }

    /** 只读取归属匹配且位于identity目录的加密证据，明文仅在本次调用内存中存在。 */
    public byte[] readIdentityEvidence(String resourceRef, Long customerId, String mallOrderNo) {
        if (customerId == null || StringUtils.isBlank(mallOrderNo) || StringUtils.isBlank(resourceRef)) {
            throw new ServiceException("身份证据归属信息不完整");
        }
        if (!isOwnedIdentityReference(resourceRef, customerId, mallOrderNo)) {
            throw new ServiceException("身份证据引用不属于当前客户和订单");
        }
        if (StringUtils.isBlank(encryptionKey)) {
            throw new ServiceException("未配置客户影像加密密钥");
        }
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            OssFactory.instance().download(resourceRef.substring("oss://".length()), output);
            String encrypted = output.toString(StandardCharsets.UTF_8);
            String base64 = EncryptUtils.decryptByAes(encrypted, encryptionKey);
            return Base64.getDecoder().decode(base64);
        } catch (RuntimeException exception) {
            throw new ServiceException("身份证据读取或解密失败");
        }
    }

    /** 加密保存供应商响应或活体帧，仅允许信用身份证据类型。 */
    public RemoteInstallmentFile storeIdentityEvidence(Long customerId, String mallOrderNo, byte[] content,
                                                       String evidenceType) {
        if (customerId == null || StringUtils.isBlank(mallOrderNo) || content == null || content.length == 0
            || content.length > MAX_SIZE || !Set.of("IDENTITY_PROVIDER_RESPONSE", "LIVENESS_CAPTURE")
            .contains(evidenceType)) {
            throw new ServiceException("身份供应商证据保存参数不合法");
        }
        if (StringUtils.isBlank(encryptionKey)) {
            throw new ServiceException("未配置客户影像加密密钥");
        }
        String key = "credit/identity/" + customerId + "/" + mallOrderNo + "/"
            + IdUtil.fastSimpleUUID() + ".enc";
        store(key, encrypt(content));
        RemoteInstallmentFile result = new RemoteInstallmentFile();
        result.setEvidenceResourceRef("oss://" + key);
        result.setEvidenceSha256(DigestUtil.sha256Hex(content));
        result.setEvidenceType(evidenceType);
        result.setSize((long) content.length);
        return result;
    }

    /** 独立存储点便于离线验证加密内容，不记录正文或密钥。 */
    protected void store(String key, byte[] encrypted) {
        OssFactory.instance().upload(key, encrypted, Options.builder().setContentType("application/octet-stream"));
    }

    private RemoteInstallmentFile uploadStoreEvidence(MultipartFile file, String mallOrderNo, Long customerId,
                                                      String evidenceType) {
        RemoteInstallmentFileOwnershipVo ownership = remoteMallService.getStoreEvidenceFileOwnership(mallOrderNo);
        if (ownership == null || !mallOrderNo.equals(ownership.getMallOrderNo())
            || !customerId.equals(ownership.getCustomerUserId())) {
            throw new ServiceException("商城订单或客户归属不匹配");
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
        if (StringUtils.isBlank(storeEncryptionKey)) {
            throw new ServiceException("未配置门店影像加密密钥");
        }
        String evidenceSha256 = DigestUtil.sha256Hex(content);
        String key = "store/evidence/" + mallOrderNo + "/" + evidenceType + "/"
            + IdUtil.fastSimpleUUID() + ".enc";
        store(key, encrypt(content, storeEncryptionKey));
        RemoteInstallmentFile result = new RemoteInstallmentFile();
        result.setEvidenceResourceRef("oss://" + key);
        result.setEvidenceSha256(evidenceSha256);
        result.setDocumentHash(DigestUtil.sha256Hex(mallOrderNo + "|" + customerId + "|" + evidenceSha256));
        result.setEvidenceType(evidenceType);
        result.setSize(file.getSize());
        return result;
    }

    private byte[] encrypt(byte[] content, String key) {
        try {
            String base64 = Base64.getEncoder().encodeToString(content);
            return EncryptUtils.encryptByAesHex(base64, key).getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException exception) {
            throw new ServiceException("客户影像加密配置或处理失败");
        }
    }

    private byte[] encrypt(byte[] content) {
        return encrypt(content, encryptionKey);
    }

    /** 授信草稿建立前由订单本人上传证件影像，存储归属使用商城客户ID，草稿建立后仍可按订单归属读取。 */
    private Long pendingDraftOwnerId(String mallOrderNo, Long customerId, String evidenceType) {
        RemoteInstallmentFileOwnershipVo ownership = remoteMallService.getInstallmentFileOwnership(mallOrderNo);
        if (ownership == null || !mallOrderNo.equals(ownership.getMallOrderNo())
            || !customerId.equals(ownership.getCustomerUserId())) {
            throw new ServiceException("商城订单或客户归属不匹配");
        }
        if (SUPPLEMENT_TYPES.contains(evidenceType)) {
            throw new ServiceException("当前订单没有待提交的风险补件");
        }
        if (!PENDING_DRAFT_TYPES.contains(evidenceType)) {
            throw new ServiceException("授信草稿尚未建立，请先保存草稿");
        }
        return ownership.getCustomerUserId();
    }

    private boolean isOwnedIdentityReference(String resourceRef, Long customerId, String mallOrderNo) {
        if (resourceRef.startsWith("oss://credit/identity/" + customerId + "/" + mallOrderNo + "/")) {
            return true;
        }
        RemoteInstallmentFileOwnershipVo ownership;
        try {
            ownership = remoteMallService.getInstallmentFileOwnership(mallOrderNo);
        } catch (RuntimeException exception) {
            return false;
        }
        return ownership != null && ownership.getCustomerUserId() != null
            && mallOrderNo.equals(ownership.getMallOrderNo())
            && resourceRef.startsWith("oss://credit/identity/" + ownership.getCustomerUserId()
            + "/" + mallOrderNo + "/");
    }

    private boolean isImage(byte[] content) {
        if (content.length >= 8) {
            byte[] png = new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
            boolean pngMatched = true;
            for (int i = 0; i < png.length; i++) {
                pngMatched &= content[i] == png[i];
            }
            if (pngMatched) {
                return true;
            }
        }
        return content.length >= 3 && (content[0] & 0xff) == 0xff
            && (content[1] & 0xff) == 0xd8 && (content[2] & 0xff) == 0xff;
    }
}
