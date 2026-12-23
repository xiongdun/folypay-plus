package com.folypay.credit.core.impl;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.identity.IdentityEvidenceStorage;
import com.folypay.credit.core.identity.IdentityProviderResult;
import com.folypay.credit.core.identity.IdentityVerificationProvider;
import com.folypay.credit.core.identity.KynectIdentityClient;
import com.folypay.credit.core.identity.KynectProtocolException;
import com.folypay.credit.core.identity.KynectResponse;
import com.folypay.credit.core.identity.StoredIdentityEvidence;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/** Kynect / ChromaLive 真实身份验证适配器；只返回统一结果和受控证据引用。 */
@Component
@ConditionalOnProperty(prefix = "credit.identity", name = "provider", havingValue = "kynect")
public class KynectIdentityVerificationProvider implements IdentityVerificationProvider {

    private final CreditIdentityProperties properties;
    private final IdentityEvidenceStorage evidenceStorage;
    private final CreditIdentityVerificationMapper verificationMapper;
    private final KynectIdentityClient client;

    public KynectIdentityVerificationProvider(CreditIdentityProperties properties,
                                              IdentityEvidenceStorage evidenceStorage,
                                              CreditIdentityVerificationMapper verificationMapper) {
        this.properties = properties;
        this.evidenceStorage = evidenceStorage;
        this.verificationMapper = verificationMapper;
        this.client = new KynectIdentityClient(properties.getKynect());
    }

    @Override
    public String providerCode() {
        return "KYNECT";
    }

    @Override
    public String providerVersion() {
        return "kynect-chromalive-h5-v1";
    }

    @Override
    public IdentityProviderResult start(RemoteIdentityVerificationBo request) {
        try {
            return switch (request.getVerificationType()) {
                case "OCR" -> startOcr(request);
                case "FACE_MATCH" -> startFaceMatch(request);
                case "LIVENESS" -> startLiveness(request);
                default -> failure("TECHNICAL_FAILURE", "KYNECT_TYPE_UNSUPPORTED");
            };
        } catch (KynectProtocolException exception) {
            return failure("TECHNICAL_FAILURE", exception.code());
        }
    }

    @Override
    public IdentityProviderResult query(CreditIdentityVerification verification) {
        if (!"LIVENESS".equals(verification.getVerificationType())) {
            return failure("TECHNICAL_FAILURE", "KYNECT_QUERY_UNSUPPORTED");
        }
        if (StringUtils.isBlank(verification.getProviderRequestId())) {
            IdentityProviderResult waiting = new IdentityProviderResult();
            waiting.setStatus("PROCESSING");
            waiting.setExpireTime(LocalDateTime.now().plus(properties.getKynect().getTokenTtl()));
            return waiting;
        }
        try {
            return livenessResult(verification, client.chromaLivenessResult(
                verification.getVerificationRequestId(), verification.getProviderRequestId()));
        } catch (KynectProtocolException exception) {
            return failure("TECHNICAL_FAILURE", exception.code());
        }
    }

    private IdentityProviderResult startOcr(RemoteIdentityVerificationBo request) {
        byte[] content = evidenceStorage.readEvidence(request.getEvidenceResourceRef(), request.getCustomerId(),
            request.getMallOrderNo());
        KynectResponse response = client.ocr(content, "identity-front.jpg", imageType(content));
        if (!response.success()) {
            return failure(response.data() == null ? "REJECT" : "TECHNICAL_FAILURE",
                "KYNECT_OCR_" + safe(response.code()));
        }
        JsonNode data = response.data();
        List<RemoteIdentityOcrFieldVo> fields = ocrFields(data);
        if (fields.isEmpty()) {
            return failure("REJECT", "OCR_FIELD_MISSING");
        }
        IdentityProviderResult result = new IdentityProviderResult();
        result.setStatus("PASS");
        result.setProviderRequestId(response.requestId());
        result.setOcrFields(new ArrayList<>(fields));
        attachRawEvidence(result, request, response);
        return result;
    }

    private IdentityProviderResult startFaceMatch(RemoteIdentityVerificationBo request) {
        CreditIdentityVerification document = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getCreditApplyNo, request.getCreditApplyNo())
            .eq(CreditIdentityVerification::getMallOrderNo, request.getMallOrderNo())
            .eq(CreditIdentityVerification::getCustomerId, request.getCustomerId())
            .eq(CreditIdentityVerification::getVerificationType, "OCR")
            .eq(CreditIdentityVerification::getValidFlag, "Y").one();
        if (document == null) {
            return failure("TECHNICAL_FAILURE", "KYNECT_IDENTITY_DOCUMENT_MISSING");
        }
        byte[] liveFrame = evidenceStorage.readEvidence(request.getEvidenceResourceRef(), request.getCustomerId(),
            request.getMallOrderNo());
        byte[] identityDocument = evidenceStorage.readEvidence(document.getEvidenceResourceRef(),
            request.getCustomerId(), request.getMallOrderNo());
        KynectResponse response = client.faceCompare(liveFrame, identityDocument);
        if (!response.success() || response.data() == null) {
            return failure("TECHNICAL_FAILURE", "KYNECT_FACE_" + safe(response.code()));
        }
        JsonNode pass = response.data().get("pass");
        JsonNode score = response.data().get("score");
        if (pass == null || !pass.isBoolean() || score == null || !score.isNumber()) {
            return failure("TECHNICAL_FAILURE", "KYNECT_FACE_RESULT_INVALID");
        }
        IdentityProviderResult result = new IdentityProviderResult();
        result.setStatus(pass.asBoolean() ? "PASS" : "REJECT");
        result.setProviderRequestId(response.requestId());
        result.setScore(score.decimalValue());
        result.setFailureCode(pass.asBoolean() ? null : "KYNECT_FACE_MISMATCH");
        attachRawEvidence(result, request, response);
        return result;
    }

    private IdentityProviderResult startLiveness(RemoteIdentityVerificationBo request) {
        String actionUrl = client.hostedLivenessUrl(request.getVerificationRequestId());
        IdentityProviderResult result = new IdentityProviderResult();
        result.setStatus("PROCESSING");
        result.setActionUrl(actionUrl);
        result.setExpireTime(LocalDateTime.now().plus(properties.getKynect().getTokenTtl()));
        return result;
    }

    private IdentityProviderResult livenessResult(CreditIdentityVerification verification, KynectResponse response) {
        if (!response.success() || response.data() == null) {
            if ("4003".equals(response.code()) || "5010".equals(response.code())) {
                IdentityProviderResult waiting = new IdentityProviderResult();
                waiting.setStatus("PROCESSING");
                waiting.setExpireTime(LocalDateTime.now().plus(properties.getKynect().getTokenTtl()));
                return waiting;
            }
            return failure("TECHNICAL_FAILURE", "KYNECT_LIVENESS_" + safe(response.code()));
        }
        JsonNode statusNode = response.data().get("liveness_status");
        String status = statusNode == null ? "" : statusNode.asText("").toLowerCase(Locale.ROOT);
        IdentityProviderResult result = new IdentityProviderResult();
        result.setProviderRequestId(verification.getProviderRequestId());
        result.setProviderDecided(true);
        switch (status) {
            case "ok" -> result.setStatus("PASS");
            case "processing", "not_started" -> {
                result.setStatus("PROCESSING");
                result.setExpireTime(LocalDateTime.now().plus(properties.getKynect().getTokenTtl()));
                return result;
            }
            case "failed", "cancelled" -> {
                result.setStatus("REJECT");
                result.setFailureCode("KYNECT_LIVENESS_" + status.toUpperCase(Locale.ROOT));
                return result;
            }
            case "timeout" -> {
                result.setStatus("EXPIRED");
                result.setFailureCode("KYNECT_LIVENESS_TIMEOUT");
                return result;
            }
            default -> {
                return failure("TECHNICAL_FAILURE", "KYNECT_LIVENESS_" + safe(status.toUpperCase(Locale.ROOT)));
            }
        }
        String frame = text(response.data(), "best_frame_image");
        if (StringUtils.isBlank(frame)) {
            frame = text(response.data(), "image_best");
        }
        byte[] capture = decodeDataUri(frame);
        if (capture == null || capture.length == 0) {
            return failure("TECHNICAL_FAILURE", "KYNECT_CAPTURE_MISSING");
        }
        StoredIdentityEvidence stored = evidenceStorage.storeEvidence(verification.getCustomerId(),
            verification.getMallOrderNo(), capture, "LIVENESS_CAPTURE");
        result.setCaptureResourceRef(stored.resourceRef());
        result.setCaptureSha256(stored.sha256());
        attachRawEvidence(result, verification.getCustomerId(), verification.getMallOrderNo(), response);
        return result;
    }

    private void attachRawEvidence(IdentityProviderResult result, RemoteIdentityVerificationBo request,
                                   KynectResponse response) {
        attachRawEvidence(result, request.getCustomerId(), request.getMallOrderNo(), response);
    }

    private void attachRawEvidence(IdentityProviderResult result, Long customerId, String mallOrderNo,
                                   KynectResponse response) {
        String raw = response.rawBody();
        if (StringUtils.isBlank(raw)) {
            return;
        }
        StoredIdentityEvidence stored = evidenceStorage.storeEvidence(customerId, mallOrderNo,
            raw.getBytes(java.nio.charset.StandardCharsets.UTF_8), "IDENTITY_PROVIDER_RESPONSE");
        result.setRawResponseRef(stored.resourceRef());
        result.setRawResponseSha256(stored.sha256());
    }

    private static List<RemoteIdentityOcrFieldVo> ocrFields(JsonNode data) {
        List<RemoteIdentityOcrFieldVo> fields = new ArrayList<>();
        if (data == null) {
            return fields;
        }
        JsonNode info = data.get("fields_info");
        if (info == null || !info.isArray()) {
            return fields;
        }
        for (JsonNode item : info) {
            String name = text(item, "field");
            String value = text(item, "value");
            if (StringUtils.isBlank(name) || StringUtils.isBlank(value)) {
                continue;
            }
            RemoteIdentityOcrFieldVo field = new RemoteIdentityOcrFieldVo();
            field.setFieldName(name);
            field.setFieldValue(value);
            JsonNode confidence = item.get("confidence");
            if (confidence != null && confidence.isNumber()) {
                BigDecimal valueAsDecimal = confidence.decimalValue();
                if (valueAsDecimal.compareTo(BigDecimal.ZERO) >= 0 && valueAsDecimal.compareTo(BigDecimal.ONE) <= 0) {
                    field.setConfidence(valueAsDecimal);
                }
            }
            fields.add(field);
        }
        return fields;
    }

    private static byte[] decodeDataUri(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            int comma = value.indexOf(',');
            String encoded = comma >= 0 ? value.substring(comma + 1) : value;
            return Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static String text(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static String imageType(byte[] content) {
        if (content != null && content.length >= 4 && (content[0] & 0xff) == 0x89 && content[1] == 0x50) {
            return "image/png";
        }
        return "image/jpeg";
    }

    private static String safe(String value) {
        if (StringUtils.isBlank(value)) {
            return "UNKNOWN";
        }
        String normalized = value.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_\\-]", "");
        return normalized.isEmpty() ? "UNKNOWN" : normalized;
    }

    private static IdentityProviderResult failure(String status, String code) {
        IdentityProviderResult result = new IdentityProviderResult();
        result.setStatus(status);
        result.setFailureCode(code);
        return result;
    }
}
