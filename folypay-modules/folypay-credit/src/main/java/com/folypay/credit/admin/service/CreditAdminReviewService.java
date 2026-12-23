package com.folypay.credit.admin.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.admin.config.CreditAdminProperties;
import com.folypay.credit.admin.domain.CreditAdminReview;
import com.folypay.credit.admin.domain.vo.CreditAdminReviewVo;
import com.folypay.credit.admin.mapper.CreditAdminReviewMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * 高风险管理命令的双人复核。申请仅保存复核单，不执行领域副作用；批准时才在同一事务内执行。
 */
@Service
@RequiredArgsConstructor
public class CreditAdminReviewService {

    private final CreditAdminReviewMapper reviewMapper;
    private final CreditAdminCommandExecutor commandExecutor;
    private final CreditAdminProperties properties;
    private final JsonMapper jsonMapper;

    /**
     * 发起双人复核申请。重复 requestId 返回首次复核单。
     */
    public CreditAdminReviewVo request(String requestId, String commandType, Long businessId, String actorId,
                                       Object payload, String expectedVersion, String reason) {
        return request(requestId, commandType, businessId, actorId, payload, expectedVersion, reason, () -> { });
    }

    /**
     * 发起双人复核申请；状态/版本等验证放在幂等边界内，首次成功后的同请求号重放直接返回原复核单。
     */
    public CreditAdminReviewVo request(String requestId, String commandType, Long businessId, String actorId,
                                       Object payload, String expectedVersion, String reason, Runnable validateBeforeCreate) {
        if (!properties.getDualReviewCommands().contains(commandType)) {
            throw new ServiceException("该命令未配置为需要双人复核:" + commandType);
        }
        requireText(expectedVersion, "expectedVersion", 128);
        requireText(reason, "reason", 500);
        Map<String, Object> command = new LinkedHashMap<>();
        command.put("commandType", commandType);
        command.put("businessId", businessId);
        command.put("payload", payload);
        command.put("expectedVersion", expectedVersion);
        command.put("reason", reason);
        commandExecutor.execute(requestId, "REVIEW_REQUEST", businessId, actorId, command, () -> {
            validateBeforeCreate.run();
            LocalDateTime now = LocalDateTime.now();
            CreditAdminReview review = new CreditAdminReview();
            review.setRequestId(requestId.trim());
            review.setCommandType(commandType);
            review.setBusinessId(businessId);
            review.setPayloadJson(write(payload));
            review.setExpectedVersion(expectedVersion.trim());
            review.setReason(reason.trim());
            review.setRequestedBy(actorId);
            review.setRequestedTime(now);
            review.setStatus("PENDING");
            reviewMapper.insert(review);
            return review.getReviewId();
        });
        return toVo(requiredByRequestId(requestId));
    }

    /**
     * 复核批准/拒绝。批准时执行 approvedAction（领域事务），申请人不得复核自己的申请。
     */
    public CreditAdminReviewVo decide(Long reviewId, String requestId, boolean approved, String note,
                                      String reviewerId, String expectedCommandType,
                                      Function<CreditAdminReview, Object> approvedAction) {
        if (!approved && StringUtils.isBlank(note)) {
            throw new ServiceException("拒绝复核必须填写复核意见");
        }
        Map<String, Object> decision = new LinkedHashMap<>();
        decision.put("reviewId", reviewId);
        decision.put("approved", approved);
        decision.put("note", note);
        commandExecutor.execute(requestId, "REVIEW_DECISION", reviewId, reviewerId, decision, () -> {
            CreditAdminReview review = requiredReview(reviewId);
            if (review.getStatus() == null || !"PENDING".equals(review.getStatus())) {
                throw new ServiceException("复核申请已处理或状态不允许复核:" + review.getStatus());
            }
            if (!Objects.equals(expectedCommandType, review.getCommandType())) {
                throw new ServiceException("复核命令类型不匹配");
            }
            if (Objects.equals(review.getRequestedBy(), reviewerId)) {
                throw new ServiceException("申请人与复核人不能相同");
            }
            LocalDateTime now = LocalDateTime.now();
            if (!approved) {
                boolean updated = reviewMapper.lambdaUpdate()
                    .set(CreditAdminReview::getStatus, "REJECTED")
                    .set(CreditAdminReview::getReviewedBy, reviewerId)
                    .set(CreditAdminReview::getReviewedTime, now)
                    .set(CreditAdminReview::getReviewNote, trimToLength(note, 500))
                    .eq(CreditAdminReview::getReviewId, reviewId)
                    .eq(CreditAdminReview::getStatus, "PENDING")
                    .update();
                if (!updated) {
                    throw new ServiceException("复核申请已被其他复核人处理");
                }
                return Map.of("reviewId", reviewId, "status", "REJECTED");
            }
            boolean updated = reviewMapper.lambdaUpdate()
                .set(CreditAdminReview::getStatus, "APPROVED")
                .set(CreditAdminReview::getReviewedBy, reviewerId)
                .set(CreditAdminReview::getReviewedTime, now)
                .set(CreditAdminReview::getReviewNote, trimToLength(note, 500))
                .eq(CreditAdminReview::getReviewId, reviewId)
                .eq(CreditAdminReview::getStatus, "PENDING")
                .update();
            if (!updated) {
                throw new ServiceException("复核申请已被其他复核人处理");
            }
            Object result = approvedAction.apply(review);
            boolean finalized = reviewMapper.lambdaUpdate()
                .set(CreditAdminReview::getStatus, "EXECUTED")
                .set(CreditAdminReview::getResultJson, write(result))
                .set(CreditAdminReview::getResultMessage, "复核通过并执行成功")
                .eq(CreditAdminReview::getReviewId, reviewId)
                .eq(CreditAdminReview::getStatus, "APPROVED")
                .update();
            if (!finalized) {
                throw new ServiceException("复核执行回执保存失败，已回滚领域动作");
            }
            return result;
        });
        return toVo(requiredReview(reviewId));
    }

    /**
     * 查询指定业务对象关联的复核记录（新的在前）。
     */
    public List<CreditAdminReviewVo> listByBusiness(String commandType, Long businessId) {
        return reviewMapper.selectList(com.baomidou.mybatisplus.core.toolkit.Wrappers.<CreditAdminReview>lambdaQuery()
                .eq(CreditAdminReview::getCommandType, commandType)
                .eq(CreditAdminReview::getBusinessId, businessId)
                .orderByDesc(CreditAdminReview::getRequestedTime))
            .stream().map(this::toVo).toList();
    }

    /**
     * 按ID读取并转换复核单，不存在时抛业务异常。
     */
    public CreditAdminReviewVo getRequired(Long reviewId) {
        return toVo(requiredReview(reviewId));
    }

    private CreditAdminReview requiredByRequestId(String requestId) {
        CreditAdminReview review = reviewMapper.lambda()
            .eq(CreditAdminReview::getRequestId, requestId.trim()).one();
        if (review == null) {
            throw new ServiceException("复核申请回执不存在");
        }
        return review;
    }

    private CreditAdminReview requiredReview(Long reviewId) {
        CreditAdminReview review = reviewId == null ? null : reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new ServiceException("复核申请不存在");
        }
        return review;
    }

    private CreditAdminReviewVo toVo(CreditAdminReview review) {
        CreditAdminReviewVo vo = new CreditAdminReviewVo();
        vo.setReviewId(review.getReviewId());
        vo.setRequestId(review.getRequestId());
        vo.setCommandType(review.getCommandType());
        vo.setBusinessId(review.getBusinessId());
        vo.setPayload(readMap(review.getPayloadJson()));
        vo.setExpectedVersion(review.getExpectedVersion());
        vo.setReason(review.getReason());
        vo.setRequestedBy(review.getRequestedBy());
        vo.setRequestedTime(review.getRequestedTime());
        vo.setStatus(review.getStatus());
        vo.setReviewedBy(review.getReviewedBy());
        vo.setReviewedTime(review.getReviewedTime());
        vo.setReviewNote(review.getReviewNote());
        vo.setResultMessage(review.getResultMessage());
        vo.setResult(readMap(review.getResultJson()));
        return vo;
    }

    private String write(Object value) {
        return jsonMapper.writeValueAsString(value);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readMap(String value) {
        if (value == null || value.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            Object parsed = jsonMapper.readValue(value, Object.class);
            if (parsed instanceof Map<?, ?> map) {
                return new LinkedHashMap<>((Map<String, Object>) map);
            }
        } catch (RuntimeException ignored) {
            // 历史或非对象载荷按空对象返回，避免一个字段损坏阻断复核详情。
        }
        return new LinkedHashMap<>();
    }

    private static void requireText(String value, String name, int max) {
        if (value == null || value.isBlank()) {
            throw new ServiceException(name + "不能为空");
        }
        if (value.trim().length() > max) {
            throw new ServiceException(name + "长度不能超过" + max);
        }
    }

    private static String trimToLength(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
