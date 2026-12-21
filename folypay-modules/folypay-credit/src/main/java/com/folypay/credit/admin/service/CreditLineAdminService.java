package com.folypay.credit.admin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.admin.domain.CreditAdminReview;
import com.folypay.credit.admin.domain.bo.CreditLineCommandBo;
import com.folypay.credit.admin.domain.bo.CreditReviewDecisionBo;
import com.folypay.credit.admin.domain.vo.CreditAdminReviewVo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditLineAdminDetailVo;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditLineLog;
import com.folypay.credit.domain.bo.CreditLineBo;
import com.folypay.credit.domain.vo.CreditLineLogVo;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineLogMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.service.ICreditLineService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 额度管理查询与命令边界。所有状态写入走既有额度领域服务，并强制版本、原因和幂等。
 */
@Service
@RequiredArgsConstructor
public class CreditLineAdminService {

    private static final String ADJUST_COMMAND = "LINE_ADJUST";

    private final CreditLineMapper lineMapper;
    private final CreditLineLogMapper lineLogMapper;
    private final CreditContractMapper contractMapper;
    private final ICreditLineService lineService;
    private final CreditAdminCommandExecutor commandExecutor;
    private final CreditAdminReviewService reviewService;
    private final JsonMapper jsonMapper;

    public PageResult<CreditLineVo> page(CreditLineBo bo, PageQuery pageQuery) {
        Page<CreditLineVo> page = lineMapper.selectAdminPage(pageQuery.build(),
            QueryBuilder.lambda(CreditLine.class)
                .eqIfPresent(CreditLine::getCustomerId, bo.getCustomerId())
                .eqIfPresent(CreditLine::getCreditContractId, bo.getCreditContractId())
                .eqIfPresent(CreditLine::getProductId, bo.getProductId())
                .eqIfText(CreditLine::getBizStatus, bo.getBizStatus())
                .betweenParams(CreditLine::getCreateTime, bo.getParams(), "beginTime", "endTime")
                .orderByDesc(CreditLine::getLineId)
                .build());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    public CreditLineAdminDetailVo detail(Long lineId) {
        CreditLineVo line = requiredLine(lineId);
        CreditLineAdminDetailVo vo = new CreditLineAdminDetailVo();
        vo.setLine(line);
        vo.setContract(line.getCreditContractId() == null ? null
            : contractMapper.selectVoById(line.getCreditContractId()));
        vo.setLogs(lineLogMapper.selectVoList(Wrappers.<CreditLineLog>lambdaQuery()
            .eq(CreditLineLog::getLineId, lineId)
            .orderByDesc(CreditLineLog::getLogId)));
        vo.setReviews(reviewService.listByBusiness(ADJUST_COMMAND, lineId));
        return vo;
    }

    public List<CreditLineLogVo> logs(Long lineId) {
        requiredLine(lineId);
        return lineLogMapper.selectVoList(Wrappers.<CreditLineLog>lambdaQuery()
            .eq(CreditLineLog::getLineId, lineId)
            .orderByAsc(CreditLineLog::getLogId));
    }

    /**
     * 发起额度调整复核；此处只创建复核单，目标额度在复核批准前不发生变化。
     */
    public CreditAdminReviewVo requestAdjustment(Long lineId, CreditLineCommandBo bo, String actorId) {
        requireCommand(bo);
        if (bo.getTargetTotal() == null || bo.getTargetTotal().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("目标总额度不能为空且不能小于零");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("targetTotal", bo.getTargetTotal());
        payload.put("reason", bo.getReason().trim());
        return reviewService.request(bo.getRequestId(), ADJUST_COMMAND, lineId, actorId,
            payload, bo.getExpectedVersion(), bo.getReason(), () -> {
                CreditLineVo line = requiredVersion(lineId, bo.getExpectedVersion());
                if (bo.getTargetTotal().compareTo(line.getUsedAmount()) < 0) {
                    throw new ServiceException("目标总额度不能小于已用额度");
                }
            });
    }

    /**
     * 复核额度调整。复核人与申请人分离由复核服务强制；批准后才调用额度领域服务。
     */
    public CreditAdminReviewVo decideAdjustment(Long reviewId, CreditReviewDecisionBo bo, String reviewerId) {
        return reviewService.decide(reviewId, bo.getRequestId(), Boolean.TRUE.equals(bo.getApproved()),
            bo.getNote(), reviewerId, ADJUST_COMMAND, review -> executeApprovedAdjustment(review, reviewerId));
    }

    public CreditCommandReceiptVo freeze(Long lineId, CreditLineCommandBo bo, String actorId) {
        return simpleCommand(lineId, "LINE_FREEZE", bo, actorId, (line, reason) -> {
            lineService.freeze(lineId, reason);
            return lineStatusResult(lineId, "FREEZE");
        });
    }

    public CreditCommandReceiptVo unfreeze(Long lineId, CreditLineCommandBo bo, String actorId) {
        return simpleCommand(lineId, "LINE_UNFREEZE", bo, actorId, (line, reason) -> {
            lineService.unfreeze(lineId, reason);
            return lineStatusResult(lineId, "UNFREEZE");
        });
    }

    private CreditCommandReceiptVo simpleCommand(Long lineId, String commandType, CreditLineCommandBo bo,
                                                 String actorId,
                                                 java.util.function.BiFunction<CreditLineVo, String, Object> action) {
        requireCommand(bo);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("reason", bo.getReason().trim());
        return commandExecutor.execute(bo.getRequestId(), commandType, lineId, actorId, payload,
            () -> action.apply(requiredVersion(lineId, bo.getExpectedVersion()), bo.getReason().trim()));
    }

    @SuppressWarnings("unchecked")
    private Object executeApprovedAdjustment(CreditAdminReview review, String reviewerId) {
        Map<String, Object> payload;
        try {
            payload = jsonMapper.readValue(review.getPayloadJson(), Map.class);
        } catch (RuntimeException exception) {
            throw new ServiceException("额度调整复核参数损坏，无法执行");
        }
        BigDecimal targetTotal = new BigDecimal(String.valueOf(payload.get("targetTotal")));
        String reason = String.valueOf(payload.get("reason"));
        CreditLineVo line = requiredVersion(review.getBusinessId(), review.getExpectedVersion());
        lineService.adjustTotal(line.getLineId(), targetTotal, reason, "ADMIN_ADJUST",
            "REVIEW:" + review.getReviewId());
        return lineStatusResult(line.getLineId(), "ADJUST");
    }

    private Map<String, Object> lineStatusResult(Long lineId, String action) {
        CreditLineVo latest = requiredLine(lineId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("lineId", lineId);
        result.put("action", action);
        result.put("bizStatus", latest.getBizStatus());
        result.put("version", latest.getVersion());
        result.put("totalAmount", latest.getTotalAmount());
        result.put("usedAmount", latest.getUsedAmount());
        result.put("availableAmount", latest.getAvailableAmount());
        result.put("frozenAmount", latest.getFrozenAmount());
        return result;
    }

    private CreditLineVo requiredLine(Long lineId) {
        CreditLineVo line = lineId == null ? null : lineMapper.selectAdminById(lineId);
        if (line == null) {
            throw new ServiceException("额度账户不存在或无权访问");
        }
        return line;
    }

    private CreditLineVo requiredVersion(Long lineId, String expectedVersion) {
        CreditLineVo line = requiredLine(lineId);
        if (expectedVersion == null || !expectedVersion.trim().equals(String.valueOf(line.getVersion()))) {
            throw new ServiceException("额度版本已变化，请刷新后重试");
        }
        return line;
    }

    private static void requireCommand(CreditLineCommandBo bo) {
        if (bo == null || bo.getReason() == null || bo.getReason().isBlank()) {
            throw new ServiceException("额度操作原因不能为空");
        }
        if (bo.getExpectedVersion() == null || bo.getExpectedVersion().isBlank()) {
            throw new ServiceException("额度读取版本不能为空");
        }
    }
}
