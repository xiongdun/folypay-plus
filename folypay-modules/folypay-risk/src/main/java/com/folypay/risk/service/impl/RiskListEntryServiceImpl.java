package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskListEntry;
import com.folypay.risk.domain.bo.RiskListEntryBo;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.enums.RiskListEntryStatus;
import com.folypay.risk.enums.RiskListUnavailablePolicy;
import com.folypay.risk.mapper.RiskListEntryMapper;
import com.folypay.risk.service.IRiskListEntryService;
import com.folypay.risk.service.RiskListUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 风险名单记录服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskListEntryServiceImpl extends ServiceImpl<RiskListEntryMapper, RiskListEntry>
    implements IRiskListEntryService {

    private static final Set<String> LIST_TYPES = Set.of("BLACK", "WHITE", "GRAY");
    private static final Set<String> SUBJECT_TYPES = Set.of(
        "CUSTOMER", "DEVICE", "PHONE", "DOCUMENT", "IDENTITY", "CONTACT", "ADDRESS",
        "BANK_ACCOUNT", "IP", "STORE");
    private static final Set<String> SOURCE_TYPES = Set.of("MANUAL", "EXTERNAL", "STRATEGY", "REGULATORY");
    private static final Set<String> ACTIONS = Set.of("PASS", "REJECT", "MANUAL", "NONE");
    private static final Set<String> CATEGORIES = Set.of("PERMANENT", "OBSERVATION", "CHALLENGE", "WHITELIST");
    private static final Set<String> APPEAL_STATUSES = Set.of("NONE", "PENDING", "APPROVED", "REJECTED");

    private final RiskListEntryMapper listEntryMapper;

    @Override
    public RiskListEntryVo queryById(Long entryId) {
        return listEntryMapper.selectVoById(entryId);
    }

    @Override
    public PageResult<RiskListEntryVo> queryPageList(RiskListEntryBo bo, PageQuery pageQuery) {
        Page<RiskListEntryVo> result = listEntryMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskListEntryVo> queryList(RiskListEntryBo bo) {
        return listEntryMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskListEntry> buildQueryWrapper(RiskListEntryBo bo) {
        return QueryBuilder.lambda(RiskListEntry.class)
            .eqIfText(RiskListEntry::getListType, bo.getListType())
            .eqIfText(RiskListEntry::getSubjectType, bo.getSubjectType())
            .eqIfText(RiskListEntry::getSubjectHash, bo.getSubjectHash())
            .eqIfText(RiskListEntry::getSourceType, bo.getSourceType())
            .eqIfText(RiskListEntry::getSourceCode, bo.getSourceCode())
            .eqIfText(RiskListEntry::getListVersion, bo.getListVersion())
            .eqIfText(RiskListEntry::getEntryStatus, bo.getEntryStatus())
            .orderByDesc(RiskListEntry::getEffectiveTime)
            .orderByDesc(RiskListEntry::getEntryId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskListEntryBo bo) {
        RiskListEntry add = MapstructUtils.convert(bo, RiskListEntry.class);
        normalizeBeforeSave(add);
        validEntityBeforeSave(add);
        try {
            boolean saved = listEntryMapper.insert(add) > 0;
            if (saved) {
                bo.setEntryId(add.getEntryId());
            }
            return saved;
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("相同对象和名单版本已存在", exception);
        }
    }

    @Override
    public Boolean updateByBo(RiskListEntryBo bo) {
        if (bo.getEntryId() == null) {
            throw new ServiceException("名单记录ID不能为空");
        }
        RiskListEntry existing = listEntryMapper.selectById(bo.getEntryId());
        if (existing == null) {
            throw new ServiceException("名单记录不存在");
        }
        RiskListEntry update = MapstructUtils.convert(bo, RiskListEntry.class);
        if (StringUtils.isBlank(update.getSubjectHash())) {
            update.setSubjectHash(StringUtils.isNotBlank(update.getSubjectValue())
                ? EncryptUtils.encryptBySha256(update.getSubjectValue().trim())
                : existing.getSubjectHash());
        }
        if (StringUtils.isBlank(update.getSubjectValue())) {
            update.setSubjectValue(existing.getSubjectValue());
        }
        normalizeBeforeSave(update);
        validEntityBeforeSave(update);
        if (!Objects.equals(existing.getListVersion(), update.getListVersion())) {
            update.setEntryId(null);
            try {
                boolean saved = listEntryMapper.insert(update) > 0;
                if (saved) {
                    bo.setEntryId(update.getEntryId());
                }
                return saved;
            } catch (DuplicateKeyException exception) {
                throw new ServiceException("相同对象和名单版本已存在", exception);
            }
        }
        if (!Objects.equals(existing.getListType(), update.getListType())
            || !Objects.equals(existing.getSubjectType(), update.getSubjectType())
            || !Objects.equals(existing.getSubjectHash(), update.getSubjectHash())) {
            throw new ServiceException("名单类型或对象标识变更必须创建新版本");
        }
        return listEntryMapper.updateById(update) > 0;
    }

    private void normalizeBeforeSave(RiskListEntry entity) {
        if (entity == null) {
            return;
        }
        if (StringUtils.isBlank(entity.getSubjectHash()) && StringUtils.isNotBlank(entity.getSubjectValue())) {
            entity.setSubjectHash(EncryptUtils.encryptBySha256(entity.getSubjectValue().trim()));
        }
        if (StringUtils.isBlank(entity.getStrategyAction())) {
            entity.setStrategyAction("NONE");
        }
    }

    private void validEntityBeforeSave(RiskListEntry entity) {
        if (entity == null) {
            throw new ServiceException("名单记录不能为空");
        }
        requireText(entity.getListType(), "名单类型");
        requireText(entity.getSubjectType(), "对象类型");
        requireText(entity.getSubjectHash(), "对象检索哈希");
        requireText(entity.getSourceType(), "来源类型");
        requireText(entity.getReasonCode(), "名单原因码");
        requireText(entity.getListVersion(), "名单数据版本");
        if (!LIST_TYPES.contains(entity.getListType())) {
            throw new ServiceException("不支持的名单类型: " + entity.getListType());
        }
        if (!SUBJECT_TYPES.contains(entity.getSubjectType())) {
            throw new ServiceException("不支持的名单对象类型: " + entity.getSubjectType());
        }
        if (!SOURCE_TYPES.contains(entity.getSourceType())) {
            throw new ServiceException("不支持的名单来源类型: " + entity.getSourceType());
        }
        if (!ACTIONS.contains(entity.getStrategyAction())) {
            throw new ServiceException("不支持的名单策略动作: " + entity.getStrategyAction());
        }
        if (entity.getEffectiveTime() == null) {
            throw new ServiceException("名单生效时间不能为空");
        }
        if (entity.getExpireTime() != null && !entity.getExpireTime().isAfter(entity.getEffectiveTime())) {
            throw new ServiceException("名单失效时间必须晚于生效时间");
        }
        if (entity.getEntryStatus() == null) {
            entity.setEntryStatus(RiskListEntryStatus.ACTIVE.getCode());
        }
        try {
            RiskListEntryStatus.valueOf(entity.getEntryStatus());
        } catch (IllegalArgumentException exception) {
            throw new ServiceException("不支持的名单记录状态: " + entity.getEntryStatus());
        }
        if (StringUtils.isBlank(entity.getListCategory())) {
            entity.setListCategory("PERMANENT");
        }
        if (!CATEGORIES.contains(entity.getListCategory())) {
            throw new ServiceException("不支持的名单分级: " + entity.getListCategory());
        }
        if (StringUtils.isBlank(entity.getAppealStatus())) {
            entity.setAppealStatus("NONE");
        }
        if (!APPEAL_STATUSES.contains(entity.getAppealStatus())) {
            throw new ServiceException("不支持的申诉状态: " + entity.getAppealStatus());
        }
        if (StringUtils.isBlank(entity.getReviewRequiredFlag())) {
            entity.setReviewRequiredFlag("N");
        }
        if (!"Y".equals(entity.getReviewRequiredFlag()) && !"N".equals(entity.getReviewRequiredFlag())) {
            throw new ServiceException("审批标志只能为Y或N");
        }
    }

    private void requireText(String value, String fieldName) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(fieldName + "不能为空");
        }
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("名单历史不允许删除，请使用停用或失效时间");
    }

    @Override
    public List<RiskListEntryVo> queryEffective(String subjectType, String subjectHash,
                                                 LocalDateTime decisionTime) {
        requireText(subjectType, "对象类型");
        requireText(subjectHash, "对象检索哈希");
        if (decisionTime == null) {
            throw new ServiceException("决策时点不能为空");
        }
        try {
            return listEntryMapper.selectEffective(subjectType, subjectHash, decisionTime).stream()
                .filter(entry -> isEffectiveAt(entry, decisionTime))
                .toList();
        } catch (RuntimeException exception) {
            throw new RiskListUnavailableException(exception);
        }
    }

    private boolean isEffectiveAt(RiskListEntryVo entry, LocalDateTime decisionTime) {
        return RiskListEntryStatus.ACTIVE.getCode().equals(entry.getEntryStatus())
            && entry.getEffectiveTime() != null
            && !entry.getEffectiveTime().isAfter(decisionTime)
            && (entry.getExpireTime() == null || entry.getExpireTime().isAfter(decisionTime));
    }

    @Override
    public RiskListMatchResultVo matchEffective(String subjectType, String subjectHash,
                                                 LocalDateTime decisionTime,
                                                 RiskListUnavailablePolicy unavailablePolicy) {
        if (unavailablePolicy == null) {
            throw new ServiceException("名单不可用策略不能为空");
        }
        try {
            return RiskListMatchResultVo.available(queryEffective(subjectType, subjectHash, decisionTime));
        } catch (RiskListUnavailableException exception) {
            if (unavailablePolicy == RiskListUnavailablePolicy.FAIL_FAST) {
                throw exception;
            }
            return RiskListMatchResultVo.degraded("名单服务暂不可用，已按显式策略降级，不能解释为真实未命中");
        }
    }
}
