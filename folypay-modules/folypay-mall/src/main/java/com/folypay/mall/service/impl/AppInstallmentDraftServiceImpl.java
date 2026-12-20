package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallInstallmentDraft;
import com.folypay.mall.domain.MallInstallmentSubmission;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.bo.AppInstallmentDraftSaveBo;
import com.folypay.mall.domain.vo.AppInstallmentDraftVo;
import com.folypay.mall.enums.InstallmentDraftSectionEnum;
import com.folypay.mall.enums.InstallmentSubmissionStatusEnum;
import com.folypay.mall.mapper.MallInstallmentDraftMapper;
import com.folypay.mall.mapper.MallInstallmentSubmissionMapper;
import com.folypay.mall.service.IAppInstallmentDraftService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;
import java.util.List;

/**
 * 客户分期分步草稿服务实现
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Service
@RequiredArgsConstructor
public class AppInstallmentDraftServiceImpl implements IAppInstallmentDraftService {

    private final AppInstallmentOrderAccess orderAccess;
    private final MallInstallmentDraftMapper draftMapper;
    private final MallInstallmentSubmissionMapper submissionMapper;
    private final MallCreditService mallCreditService;
    private final MallInstallmentProperties installmentProperties;
    private final JsonMapper jsonMapper;

    @Override
    public List<AppInstallmentDraftVo> list(String orderNo) {
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, currentUserId());
        boolean readOnly = hasReadOnlySubmission(order);
        return draftMapper.selectList(QueryBuilder.lambda(MallInstallmentDraft.class)
                .eq(MallInstallmentDraft::getOrderId, order.getOrderId())
                .eq(MallInstallmentDraft::getUserId, order.getUserId())
                .orderByAsc(MallInstallmentDraft::getSection)
                .build())
            .stream().map(draft -> toVo(draft, readOnly)).toList();
    }

    @Override
    public AppInstallmentDraftVo get(String orderNo, String section) {
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, currentUserId());
        String validSection = validSection(section);
        MallInstallmentDraft draft = findDraft(order, validSection);
        boolean readOnly = hasReadOnlySubmission(order);
        if (draft == null) {
            AppInstallmentDraftVo empty = new AppInstallmentDraftVo();
            empty.setOrderId(order.getOrderId());
            empty.setSection(validSection);
            empty.setContent("");
            empty.setVersion(0);
            empty.setReadOnly(readOnly);
            return empty;
        }
        return toVo(draft, readOnly);
    }

    @Override
    public AppInstallmentDraftVo save(String orderNo, String section, AppInstallmentDraftSaveBo bo) {
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, currentUserId());
        String validSection = validSection(section);
        if (hasReadOnlySubmission(order)) {
            throw new ServiceException("正式资料已提交或结果待确认,草稿已只读");
        }
        if (isEmptyContent(bo.getContent()) && bo.getVersion() == 0) {
            // 首次空草稿没有恢复价值,直接返回版本0,避免无意义敏感记录。
            return get(orderNo, validSection);
        }

        MallInstallmentDraft existing = findDraft(order, validSection);
        if (existing == null) {
            if (!installmentProperties.getJourney().isEnabled() && !hasJourneyHistory(order)) {
                throw new ServiceException("分期新旅程暂未开放");
            }
            if (bo.getVersion() != 0) {
                throw new ServiceException("草稿版本冲突,请刷新后重试");
            }
            MallInstallmentDraft draft = new MallInstallmentDraft();
            draft.setDraftId(IdWorker.getId());
            draft.setOrderId(order.getOrderId());
            draft.setUserId(order.getUserId());
            draft.setSection(validSection);
            draft.setContent(bo.getContent());
            draft.setVersion(1);
            draft.setCreateTime(MallTime.now());
            draft.setUpdateTime(MallTime.now());
            try {
                draftMapper.insert(draft);
            } catch (DuplicateKeyException exception) {
                throw new ServiceException("草稿版本冲突,请刷新后重试");
            }
            return toVo(draftMapper.selectById(draft.getDraftId()), false);
        }

        if (!existing.getVersion().equals(bo.getVersion())) {
            throw new ServiceException("草稿版本冲突,请刷新后重试");
        }
        if (isEmptyContent(bo.getContent()) && !isEmptyContent(existing.getContent())) {
            throw new ServiceException("空草稿不能覆盖已有非空资料");
        }
        existing.setContent(bo.getContent());
        existing.setUpdateTime(MallTime.now());
        if (draftMapper.updateById(existing) == 0) {
            throw new ServiceException("草稿版本冲突,请刷新后重试");
        }
        return toVo(draftMapper.selectById(existing.getDraftId()), false);
    }

    private MallInstallmentDraft findDraft(MallOrder order, String section) {
        return draftMapper.selectOne(QueryBuilder.lambda(MallInstallmentDraft.class)
            .eq(MallInstallmentDraft::getOrderId, order.getOrderId())
            .eq(MallInstallmentDraft::getUserId, order.getUserId())
            .eq(MallInstallmentDraft::getSection, section)
            .build());
    }

    private boolean hasJourneyHistory(MallOrder order) {
        boolean draftExists = draftMapper.exists(QueryBuilder.lambda(MallInstallmentDraft.class)
            .eq(MallInstallmentDraft::getOrderId, order.getOrderId())
            .eq(MallInstallmentDraft::getUserId, order.getUserId())
            .build());
        return draftExists || submissionMapper.exists(QueryBuilder.lambda(MallInstallmentSubmission.class)
            .eq(MallInstallmentSubmission::getOrderId, order.getOrderId())
            .eq(MallInstallmentSubmission::getUserId, order.getUserId())
            .build());
    }

    private boolean hasReadOnlySubmission(MallOrder order) {
        List<String> statuses = Arrays.stream(InstallmentSubmissionStatusEnum.values())
            .map(Enum::name).filter(InstallmentSubmissionStatusEnum::isReadOnly).toList();
        boolean submitted = submissionMapper.exists(QueryBuilder.lambda(MallInstallmentSubmission.class)
            .eq(MallInstallmentSubmission::getOrderId, order.getOrderId())
            .eq(MallInstallmentSubmission::getUserId, order.getUserId())
            .in(MallInstallmentSubmission::getStatus, statuses)
            .build());
        if (submitted) {
            return true;
        }
        try {
            RemoteCreditJourneyVo credit = mallCreditService.queryInstallmentJourney(order, order.getUserId());
            if (credit != null && order.getOrderNo().equals(credit.getMallOrderNo())
                && StringUtils.equals(order.getCreditApplyNo(), credit.getCreditApplyNo())) {
                String contractStatus = credit.getContractStatus();
                return credit.getSignedTime() != null || StringUtils.isNotBlank(credit.getEvidenceResourceRef())
                    || "SIGNED".equals(contractStatus) || "COMPLETED".equals(contractStatus)
                    || "RESCINDED".equals(contractStatus) || "REVISION_PENDING".equals(contractStatus);
            }
        } catch (RuntimeException ignored) {
            // credit不可用时不伪造签约状态;已有正式提交仍由本地幂等记录强制只读。
        }
        return false;
    }

    private String validSection(String section) {
        try {
            return InstallmentDraftSectionEnum.valueOf(StringUtils.upperCase(section)).name();
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ServiceException("不支持的草稿分步:" + section);
        }
    }

    private AppInstallmentDraftVo toVo(MallInstallmentDraft draft, boolean readOnly) {
        AppInstallmentDraftVo vo = new AppInstallmentDraftVo();
        vo.setOrderId(draft.getOrderId());
        vo.setSection(draft.getSection());
        vo.setContent(draft.getContent());
        vo.setVersion(draft.getVersion());
        vo.setReadOnly(readOnly);
        vo.setUpdateTime(draft.getUpdateTime());
        return vo;
    }

    private boolean isEmptyContent(String content) {
        if (StringUtils.isBlank(content)) {
            return true;
        }
        try {
            return isEmptyNode(jsonMapper.readTree(content));
        } catch (RuntimeException exception) {
            throw new ServiceException("content: 草稿内容必须为合法JSON");
        }
    }

    private boolean isEmptyNode(JsonNode node) {
        if (node == null || node.isNull()) {
            return true;
        }
        if (node.isTextual()) {
            return StringUtils.isBlank(node.textValue());
        }
        if (node.isObject()) {
            return node.isEmpty() || node.properties().stream().allMatch(entry -> isEmptyNode(entry.getValue()));
        }
        if (node.isArray()) {
            return node.isEmpty() || node.valueStream().allMatch(this::isEmptyNode);
        }
        return false;
    }

    /** 当前登录客户ID,不接受请求报文传入的客户身份。 */
    Long currentUserId() {
        return LoginHelper.getUserId();
    }
}
