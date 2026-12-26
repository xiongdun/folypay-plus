package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskListEntry;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.mapper.RiskListEntryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * 名单分级与生命周期管理：观察到期自动失效、挑战名单要求加验、
 * 永久名单审批与申诉纠正轨迹保留（不物理删除原记录）。
 */
@RequiredArgsConstructor
@Service
public class RiskListLifecycleService {

    private static final int MAX_REMARK_LENGTH = 500;

    private final RiskListEntryMapper listEntryMapper;

    /**
     * 将到达失效时间的有效名单自动置为 EXPIRED，保留历史记录。
     */
    @Transactional(rollbackFor = Exception.class)
    public int expireOverdue(LocalDateTime now) {
        LocalDateTime reference = now == null ? LocalDateTime.now() : now;
        List<RiskListEntry> rows = listEntryMapper.selectExpired(reference);
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        int expired = 0;
        for (RiskListEntry row : rows) {
            row.setEntryStatus("EXPIRED");
            row.setUpdateTime(reference);
            row.setRemark(appendRemark(row.getRemark(), "EXPIRED:" + reference));
            if (listEntryMapper.updateById(row) <= 0) {
                throw new ServiceException("名单自动过期更新失败");
            }
            expired++;
        }
        return expired;
    }

    /**
     * 永久名单审批：通过后生效，拒绝后停用，记录审批人、时间与意见。
     */
    @Transactional(rollbackFor = Exception.class)
    public RiskListEntry approvePermanent(Long entryId, String approver, boolean approved, String comment) {
        RiskListEntry entry = requireEntry(entryId);
        if (!"PERMANENT".equalsIgnoreCase(StringUtils.blankToDefault(entry.getListCategory(), ""))) {
            throw new ServiceException("仅永久名单需要永久项审批");
        }
        if (StringUtils.isBlank(approver)) {
            throw new ServiceException("审批人不能为空");
        }
        if (entry.getCreateBy() != null && approver.trim().equals(String.valueOf(entry.getCreateBy()))) {
            throw new ServiceException("审批人不能与创建人相同");
        }
        LocalDateTime now = LocalDateTime.now();
        entry.setReviewRequiredFlag("N");
        entry.setEntryStatus(approved ? "ACTIVE" : "INACTIVE");
        entry.setUpdateTime(now);
        entry.setRemark(appendRemark(entry.getRemark(), (approved ? "APPROVED:" : "APPROVAL_REJECTED:")
            + approver.trim() + ":" + now + ":" + StringUtils.blankToDefault(comment, "")));
        if (listEntryMapper.updateById(entry) <= 0) {
            throw new ServiceException("永久名单审批保存失败");
        }
        return entry;
    }

    /**
     * 根据名单分级输出动作：白名单放行、挑战名单加验、观察名单观察、永久名单限制或复核。
     */
    public String resolveCategoryAction(RiskListEntry entry) {
        if (entry == null) {
            return "NONE";
        }
        String category = StringUtils.blankToDefault(entry.getListCategory(), "PERMANENT")
            .trim().toUpperCase(Locale.ROOT);
        String listType = StringUtils.blankToDefault(entry.getListType(), "").trim().toUpperCase(Locale.ROOT);
        if ("WHITELIST".equals(category) || "WHITE".equals(listType)) {
            return "ALLOW";
        }
        return switch (category) {
            case "CHALLENGE" -> "STEP_UP";
            case "OBSERVATION" -> "OBSERVE";
            default -> "REVIEW";
        };
    }

    /**
     * 汇总多笔命中分级动作；挑战名单优先要求加验，不直接等同拒绝。
     */
    public String requiredActionForEntries(List<RiskListEntryVo> entries) {
        if (entries == null || entries.isEmpty()) {
            return "NONE";
        }
        boolean observe = false;
        boolean allow = false;
        boolean review = false;
        for (RiskListEntryVo entry : entries) {
            if (entry == null) {
                continue;
            }
            String category = StringUtils.blankToDefault(entry.getListCategory(), "PERMANENT")
                .trim().toUpperCase(Locale.ROOT);
            String listType = StringUtils.blankToDefault(entry.getListType(), "").trim().toUpperCase(Locale.ROOT);
            if ("CHALLENGE".equals(category)) {
                return "STEP_UP";
            }
            if ("WHITELIST".equals(category) || "WHITE".equals(listType)) {
                allow = true;
            } else if ("OBSERVATION".equals(category)) {
                observe = true;
            } else {
                review = true;
            }
        }
        if (review) {
            return "REVIEW";
        }
        if (observe) {
            return "OBSERVE";
        }
        return allow ? "ALLOW" : "NONE";
    }

    /**
     * 提交名单误判申诉，进入待复核状态。
     */
    @Transactional(rollbackFor = Exception.class)
    public RiskListEntry submitAppeal(Long entryId, String evidence, String applicant) {
        RiskListEntry entry = requireEntry(entryId);
        if (StringUtils.isBlank(evidence)) {
            throw new ServiceException("申诉证据不能为空");
        }
        if ("APPROVED".equalsIgnoreCase(entry.getAppealStatus())) {
            throw new ServiceException("该名单记录已完成纠正，不能重复申诉");
        }
        LocalDateTime now = LocalDateTime.now();
        entry.setAppealStatus("PENDING");
        entry.setUpdateTime(now);
        entry.setRemark(appendRemark(entry.getRemark(), "APPEAL:" + StringUtils.blankToDefault(applicant, "")
            + ":" + now + ":" + evidence.trim()));
        if (listEntryMapper.updateById(entry) <= 0) {
            throw new ServiceException("名单申诉保存失败");
        }
        return entry;
    }

    /**
     * 复核申诉：确认误判时停止命中并保留原记录、纠正轨迹与失效时间，不物理删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public RiskListEntry reviewAppeal(Long entryId, boolean approved, String reviewer, String reason) {
        RiskListEntry entry = requireEntry(entryId);
        if (!"PENDING".equalsIgnoreCase(StringUtils.blankToDefault(entry.getAppealStatus(), ""))) {
            throw new ServiceException("名单记录不存在待复核申诉");
        }
        if (StringUtils.isBlank(reviewer)) {
            throw new ServiceException("复核人不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        entry.setAppealStatus(approved ? "APPROVED" : "REJECTED");
        if (approved) {
            entry.setEntryStatus("INACTIVE");
            entry.setExpireTime(now);
        }
        entry.setUpdateTime(now);
        entry.setRemark(appendRemark(entry.getRemark(), (approved ? "APPEAL_APPROVED:" : "APPEAL_REJECTED:")
            + reviewer.trim() + ":" + now + ":" + StringUtils.blankToDefault(reason, "")));
        if (listEntryMapper.updateById(entry) <= 0) {
            throw new ServiceException("名单申诉复核保存失败");
        }
        return entry;
    }

    private RiskListEntry requireEntry(Long entryId) {
        if (entryId == null) {
            throw new ServiceException("名单记录ID不能为空");
        }
        RiskListEntry entry = listEntryMapper.selectById(entryId);
        if (entry == null) {
            throw new ServiceException("名单记录不存在");
        }
        return entry;
    }

    private String appendRemark(String existing, String trace) {
        String combined = StringUtils.isBlank(existing) ? trace : existing + " | " + trace;
        if (combined.length() <= MAX_REMARK_LENGTH) {
            return combined;
        }
        return combined.substring(combined.length() - MAX_REMARK_LENGTH);
    }
}
