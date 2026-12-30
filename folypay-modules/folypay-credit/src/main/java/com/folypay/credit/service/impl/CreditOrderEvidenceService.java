package com.folypay.credit.service.impl;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.api.domain.RemoteOrderEvidenceAssetVo;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.domain.CreditInstallmentCommand;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 订单信贷影像证据只读汇总：证件照、活体/人脸、合同签名，模拟占位引用不标记可用。 */
@Service
@RequiredArgsConstructor
public class CreditOrderEvidenceService {

    public static final String STATE_AVAILABLE = "AVAILABLE";
    public static final String STATE_UNAVAILABLE = "UNAVAILABLE";
    public static final String REASON_MISSING = "MISSING";
    public static final String REASON_MOCK = "MOCK_PLACEHOLDER";
    public static final String REASON_UNSUPPORTED = "UNSUPPORTED";

    private static final List<String> SIGN_COMMAND_TYPES = List.of("OFFER_SIGN_V2", "CONTRACT_SIGN", "OFFER_SIGN");

    private final CreditApplyMapper applyMapper;
    private final CreditApplyVersionMapper creditApplyVersionMapper;
    private final CreditIdentityVerificationMapper verificationMapper;
    private final CreditInstallmentCommandMapper commandMapper;
    private final JsonMapper jsonMapper;

    public List<RemoteOrderEvidenceAssetVo> getOrderEvidenceAssets(String mallOrderNo) {
        List<RemoteOrderEvidenceAssetVo> assets = new ArrayList<>();
        if (StringUtils.isBlank(mallOrderNo)) {
            return assets;
        }
        CreditApply apply = findLatestApply(mallOrderNo);
        Map<String, String> documents = apply == null ? Map.of() : documents(apply.getApplyId());
        assets.add(creditAsset("IDENTITY_DOCUMENT", "INE_FRONT", documents.get("INE_FRONT"),
            creditPattern("identity", mallOrderNo), null));
        assets.add(creditAsset("IDENTITY_DOCUMENT", "INE_BACK", documents.get("INE_BACK"),
            creditPattern("identity", mallOrderNo), null));

        CreditIdentityVerification liveness = apply == null ? null : findLiveness(apply.getApplyId());
        String captureRef = liveness == null ? null : liveness.getCaptureResourceRef();
        LocalDateTime livenessTime = liveness == null ? null
            : (liveness.getCompletedTime() != null ? liveness.getCompletedTime() : liveness.getUpdateTime());
        RemoteOrderEvidenceAssetVo livenessAsset = creditAsset("LIVENESS", "LIVENESS", captureRef,
            creditPattern("identity", mallOrderNo), livenessTime);
        assets.add(livenessAsset);
        RemoteOrderEvidenceAssetVo faceAsset = new RemoteOrderEvidenceAssetVo();
        faceAsset.setCategory("LIVENESS");
        faceAsset.setCode("FACE_MATCH");
        faceAsset.setState(livenessAsset.getState());
        faceAsset.setUnavailableReason(livenessAsset.getUnavailableReason());
        faceAsset.setResourceRef(livenessAsset.getResourceRef());
        faceAsset.setCapturedAt(livenessTime);
        assets.add(faceAsset);

        CreditInstallmentCommand sign = findLatestSign(mallOrderNo);
        assets.add(creditAsset("SIGNATURE", "SIGNATURE",
            sign == null ? null : sign.getEvidenceResourceRef(),
            creditPattern("contract", mallOrderNo), sign == null ? null : sign.getCreateTime()));
        return assets;
    }

    private CreditApply findLatestApply(String mallOrderNo) {
        return applyMapper.selectOne(QueryBuilder.lambda(CreditApply.class)
            .eq(true, CreditApply::getMallOrderNo, mallOrderNo)
            .orderByDesc(CreditApply::getApplyId).last("limit 1").build());
    }

    private Map<String, String> documents(Long applyId) {
        if (creditApplyVersionMapper == null) {
            return Map.of();
        }
        CreditApplyVersion version = creditApplyVersionMapper.selectLatestByApplyId(applyId);
        if (version == null || StringUtils.isBlank(version.getPayloadData())) {
            return Map.of();
        }
        Map<String, String> documents = new LinkedHashMap<>();
        try {
            JsonNode root = jsonMapper.readTree(version.getPayloadData());
            JsonNode rows = root == null ? null : root.get("documents");
            if (rows != null && rows.isArray()) {
                for (JsonNode row : rows) {
                    String docType = text(row, "docType");
                    String fileUrl = text(row, "fileUrl");
                    if (StringUtils.isNotBlank(docType) && !documents.containsKey(docType)) {
                        documents.put(docType, fileUrl);
                    }
                }
            }
        } catch (RuntimeException exception) {
            return Map.of();
        }
        return documents;
    }

    private CreditIdentityVerification findLiveness(Long applyId) {
        return verificationMapper.selectOne(QueryBuilder.lambda(CreditIdentityVerification.class)
            .eq(true, CreditIdentityVerification::getApplyId, applyId)
            .eq(true, CreditIdentityVerification::getVerificationType, "LIVENESS")
            .orderByDesc(CreditIdentityVerification::getVerificationId).last("limit 1").build());
    }

    private CreditInstallmentCommand findLatestSign(String mallOrderNo) {
        return commandMapper.selectOne(QueryBuilder.lambda(CreditInstallmentCommand.class)
            .eq(true, CreditInstallmentCommand::getMallOrderNo, mallOrderNo)
            .in(true, CreditInstallmentCommand::getCommandType, SIGN_COMMAND_TYPES)
            .eq(true, CreditInstallmentCommand::getStatus, "SUCCESS")
            .isNotNull(CreditInstallmentCommand::getEvidenceResourceRef)
            .orderByDesc(CreditInstallmentCommand::getCommandId).last("limit 1").build());
    }

    private RemoteOrderEvidenceAssetVo creditAsset(String category, String code, String resourceRef,
                                                   Pattern realRef, LocalDateTime capturedAt) {
        RemoteOrderEvidenceAssetVo asset = new RemoteOrderEvidenceAssetVo();
        asset.setCategory(category);
        asset.setCode(code);
        asset.setCapturedAt(capturedAt);
        if (StringUtils.isBlank(resourceRef)) {
            asset.setState(STATE_UNAVAILABLE);
            asset.setUnavailableReason(REASON_MISSING);
        } else if (resourceRef.contains("/mock/")) {
            asset.setState(STATE_UNAVAILABLE);
            asset.setUnavailableReason(REASON_MOCK);
        } else if (!realRef.matcher(resourceRef).matches()) {
            asset.setState(STATE_UNAVAILABLE);
            asset.setUnavailableReason(REASON_UNSUPPORTED);
        } else {
            asset.setState(STATE_AVAILABLE);
            asset.setResourceRef(resourceRef);
        }
        return asset;
    }

    private static Pattern creditPattern(String area, String mallOrderNo) {
        return Pattern.compile("^oss://credit/" + area + "/\\d+/" + Pattern.quote(mallOrderNo) + "/[^/]+\\.enc$");
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }
}
