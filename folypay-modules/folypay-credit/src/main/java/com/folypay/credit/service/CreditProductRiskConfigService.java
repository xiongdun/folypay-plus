package com.folypay.credit.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CreditProductRiskConfig;
import com.folypay.credit.domain.bo.CreditProductRiskConfigBo;
import com.folypay.credit.domain.vo.CreditProductRiskConfigVo;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.CreditProductRiskConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 信贷产品风险配置版本化：草稿、审批、定时生效与回滚；配置变更只作用于新申请与新决策，
 * 不改写既有合同、借据和历史决策。
 */
@RequiredArgsConstructor
@Service
public class CreditProductRiskConfigService {

    private static final Set<String> EDITABLE_STATUSES = Set.of("DRAFT", "REJECTED");
    private static final Set<String> SUBMITTABLE_STATUSES = Set.of("DRAFT");
    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_PENDING = "PENDING_APPROVAL";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String STATUS_ROLLED_BACK = "ROLLED_BACK";

    private final CreditProductRiskConfigMapper riskConfigMapper;
    private final CreditProductMapper productMapper;
    private final JsonMapper jsonMapper;

    public List<CreditProductRiskConfigVo> list(Long productId) {
        List<CreditProductRiskConfig> configs = productId == null
            ? riskConfigMapper.selectList(QueryBuilder.lambda(CreditProductRiskConfig.class)
                .orderByDesc(CreditProductRiskConfig::getRiskConfigId).build())
            : riskConfigMapper.selectByProductId(productId);
        return configs.stream().map(config -> MapstructUtils.convert(config, CreditProductRiskConfigVo.class)).toList();
    }

    public CreditProductRiskConfigVo detail(Long riskConfigId) {
        CreditProductRiskConfig config = riskConfigId == null ? null : riskConfigMapper.selectById(riskConfigId);
        if (config == null) {
            throw new ServiceException("产品风险配置版本不存在: " + riskConfigId);
        }
        return MapstructUtils.convert(config, CreditProductRiskConfigVo.class);
    }

    @Transactional(rollbackFor = Exception.class)
    public CreditProductRiskConfigVo createDraft(CreditProductRiskConfigBo bo) {
        if (bo == null || bo.getProductId() == null) {
            throw new ServiceException("产品风险配置缺少产品ID");
        }
        CreditProduct product = productMapper.selectById(bo.getProductId());
        if (product == null) {
            throw new ServiceException("产品不存在: " + bo.getProductId());
        }
        normalizeAndValidate(bo);
        List<CreditProductRiskConfig> existing = riskConfigMapper.selectByProductId(bo.getProductId());
        CreditProductRiskConfig previous = existing.stream()
            .max((left, right) -> Integer.compare(left.getVersionNo() == null ? 0 : left.getVersionNo(),
                right.getVersionNo() == null ? 0 : right.getVersionNo())).orElse(null);
        int nextVersion = Math.max(riskConfigMapper.selectMaxVersion(bo.getProductId()) == null ? 0
            : riskConfigMapper.selectMaxVersion(bo.getProductId()),
            previous == null || previous.getVersionNo() == null ? 0 : previous.getVersionNo()) + 1;
        LocalDateTime now = LocalDateTime.now();
        CreditProductRiskConfig config = new CreditProductRiskConfig();
        config.setRiskConfigId(IdWorker.getId());
        config.setProductId(bo.getProductId());
        config.setVersionNo(nextVersion);
        config.setConfigStatus(STATUS_DRAFT);
        copyConfig(bo, config);
        if (StringUtils.isBlank(config.getCatCalcVersion())) {
            config.setCatCalcVersion("CAT_V1");
        }
        config.setAutoEffectiveFlag(StringUtils.isBlank(config.getAutoEffectiveFlag()) ? "N"
            : config.getAutoEffectiveFlag().trim().toUpperCase());
        config.setChangeSummary(buildChangeSummary(previous, config, bo.getChangeSummary()));
        config.setEffectiveTime(config.getEffectiveTime() == null ? now : config.getEffectiveTime());
        config.setConfigHash(hash(config));
        config.setCreateTime(now);
        config.setUpdateTime(now);
        config.setDelFlag("0");
        if (riskConfigMapper.insert(config) <= 0) {
            throw new ServiceException("产品风险配置草稿保存失败");
        }
        return detail(config.getRiskConfigId());
    }

    @Transactional(rollbackFor = Exception.class)
    public CreditProductRiskConfigVo updateDraft(CreditProductRiskConfigBo bo) {
        CreditProductRiskConfig existing = requireConfig(bo == null ? null : bo.getRiskConfigId());
        if (!EDITABLE_STATUSES.contains(existing.getConfigStatus())) {
            throw new ServiceException("仅草稿或已拒绝配置可修改，已提交、批准或生效版本不可修改");
        }
        normalizeAndValidate(bo);
        CreditProductRiskConfig previous = riskConfigMapper.selectByProductId(existing.getProductId()).stream()
            .filter(config -> !Objects.equals(config.getRiskConfigId(), existing.getRiskConfigId()))
            .max((left, right) -> Integer.compare(left.getVersionNo() == null ? 0 : left.getVersionNo(),
                right.getVersionNo() == null ? 0 : right.getVersionNo())).orElse(null);
        copyConfig(bo, existing);
        existing.setConfigStatus(STATUS_DRAFT);
        existing.setAutoEffectiveFlag(StringUtils.isBlank(existing.getAutoEffectiveFlag()) ? "N"
            : existing.getAutoEffectiveFlag().trim().toUpperCase());
        if (StringUtils.isNotBlank(bo.getChangeSummary())) {
            existing.setChangeSummary(truncate(bo.getChangeSummary(), 1000));
        } else {
            existing.setChangeSummary(buildChangeSummary(previous, existing, null));
        }
        existing.setConfigHash(hash(existing));
        existing.setUpdateTime(LocalDateTime.now());
        if (riskConfigMapper.updateById(existing) <= 0) {
            throw new ServiceException("产品风险配置草稿更新失败");
        }
        return detail(existing.getRiskConfigId());
    }

    @Transactional(rollbackFor = Exception.class)
    public CreditProductRiskConfigVo submit(Long riskConfigId, String submittedBy) {
        CreditProductRiskConfig config = requireConfig(riskConfigId);
        if (!SUBMITTABLE_STATUSES.contains(config.getConfigStatus())) {
            throw new ServiceException("仅草稿配置可提交审批");
        }
        if (StringUtils.isBlank(submittedBy)) {
            throw new ServiceException("配置提交人不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        config.setSubmittedBy(submittedBy);
        config.setSubmittedTime(now);
        config.setConfigStatus(STATUS_PENDING);
        config.setUpdateTime(now);
        if (riskConfigMapper.updateById(config) <= 0) {
            throw new ServiceException("产品风险配置提交审批失败");
        }
        return detail(riskConfigId);
    }

    @Transactional(rollbackFor = Exception.class)
    public CreditProductRiskConfigVo approve(Long riskConfigId, String approvedBy, String opinion) {
        CreditProductRiskConfig config = requireConfig(riskConfigId);
        if (!STATUS_PENDING.equals(config.getConfigStatus())) {
            throw new ServiceException("仅待审批配置可审批通过");
        }
        if (StringUtils.isBlank(approvedBy)) {
            throw new ServiceException("配置审批人不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        config.setApprovedBy(approvedBy);
        config.setApprovedTime(now);
        config.setConfigStatus(STATUS_APPROVED);
        if (config.getEffectiveTime() == null) {
            config.setEffectiveTime(now);
        }
        config.setRemark(appendRemark(config.getRemark(), opinion));
        config.setUpdateTime(now);
        if (riskConfigMapper.updateById(config) <= 0) {
            throw new ServiceException("产品风险配置审批保存失败");
        }
        activateDue(config.getProductId(), now);
        return detail(riskConfigId);
    }

    @Transactional(rollbackFor = Exception.class)
    public CreditProductRiskConfigVo reject(Long riskConfigId, String rejectedBy, String reason) {
        CreditProductRiskConfig config = requireConfig(riskConfigId);
        if (!STATUS_PENDING.equals(config.getConfigStatus())) {
            throw new ServiceException("仅待审批配置可拒绝");
        }
        if (StringUtils.isBlank(reason)) {
            throw new ServiceException("配置拒绝原因不能为空");
        }
        config.setConfigStatus(STATUS_REJECTED);
        config.setApprovedBy(rejectedBy);
        config.setApprovedTime(LocalDateTime.now());
        config.setRemark(appendRemark(config.getRemark(), "REJECTED:" + reason));
        config.setUpdateTime(LocalDateTime.now());
        if (riskConfigMapper.updateById(config) <= 0) {
            throw new ServiceException("产品风险配置拒绝状态保存失败");
        }
        return detail(riskConfigId);
    }

    /**
     * 将到期已批准版本切换为生效中，并把上一生效版本置为已回滚；历史版本仍可查询。
     */
    @Transactional(rollbackFor = Exception.class)
    public CreditProductRiskConfigVo activateDue(Long productId, LocalDateTime now) {
        if (productId == null || now == null) {
            return null;
        }
        List<CreditProductRiskConfig> configs = riskConfigMapper.selectByProductId(productId);
        CreditProductRiskConfig due = configs.stream()
            .filter(config -> STATUS_APPROVED.equals(config.getConfigStatus()))
            .filter(config -> config.getEffectiveTime() != null && !config.getEffectiveTime().isAfter(now))
            .filter(config -> config.getExpireTime() == null || config.getExpireTime().isAfter(now))
            .max((left, right) -> Integer.compare(left.getVersionNo() == null ? 0 : left.getVersionNo(),
                right.getVersionNo() == null ? 0 : right.getVersionNo())).orElse(null);
        if (due == null) {
            return null;
        }
        CreditProductRiskConfig current = configs.stream()
            .filter(config -> STATUS_ACTIVE.equals(config.getConfigStatus()))
            .findFirst().orElse(null);
        if (current != null) {
            current.setConfigStatus(STATUS_ROLLED_BACK);
            current.setExpireTime(due.getEffectiveTime());
            current.setUpdateTime(now);
            riskConfigMapper.updateById(current);
        }
        due.setConfigStatus(STATUS_ACTIVE);
        due.setUpdateTime(now);
        if (riskConfigMapper.updateById(due) <= 0) {
            throw new ServiceException("产品风险配置生效失败: " + due.getRiskConfigId());
        }
        CreditProduct product = productMapper.selectById(productId);
        if (product != null) {
            product.setCurrentRiskConfigId(due.getRiskConfigId());
            product.setUpdateTime(now);
            productMapper.updateById(product);
        }
        return detail(due.getRiskConfigId());
    }

    /**
     * 新申请/新决策读取当前时间生效的产品风险配置；无配置时返回 null 由调用方走旧产品配置。
     */
    @Transactional(rollbackFor = Exception.class)
    public CreditProductRiskConfig resolveActive(Long productId, LocalDateTime decisionTime) {
        if (productId == null) {
            return null;
        }
        LocalDateTime now = decisionTime == null ? LocalDateTime.now() : decisionTime;
        activateDue(productId, now);
        CreditProductRiskConfig active = riskConfigMapper.selectActiveByProductId(productId);
        if (active == null) {
            return null;
        }
        if (active.getEffectiveTime() != null && active.getEffectiveTime().isAfter(now)) {
            return null;
        }
        if (active.getExpireTime() != null && !active.getExpireTime().isAfter(now)) {
            return null;
        }
        return active;
    }

    @Transactional(rollbackFor = Exception.class)
    public CreditProductRiskConfigVo rollback(Long riskConfigId, String operatorId, String reason) {
        CreditProductRiskConfig current = requireConfig(riskConfigId);
        if (!STATUS_ACTIVE.equals(current.getConfigStatus())
            && !STATUS_ROLLED_BACK.equals(current.getConfigStatus())) {
            throw new ServiceException("仅生效中或已替换版本可执行回滚");
        }
        List<CreditProductRiskConfig> configs = riskConfigMapper.selectByProductId(current.getProductId());
        CreditProductRiskConfig target = configs.stream()
            .filter(config -> !Objects.equals(config.getRiskConfigId(), current.getRiskConfigId()))
            .filter(config -> config.getVersionNo() != null && config.getVersionNo() < current.getVersionNo())
            .filter(config -> !STATUS_DRAFT.equals(config.getConfigStatus())
                && !STATUS_PENDING.equals(config.getConfigStatus())
                && !STATUS_REJECTED.equals(config.getConfigStatus()))
            .max((left, right) -> Integer.compare(left.getVersionNo(), right.getVersionNo())).orElse(null);
        if (target == null) {
            throw new ServiceException("没有可回滚的历史风险配置版本");
        }
        LocalDateTime now = LocalDateTime.now();
        if (STATUS_ACTIVE.equals(current.getConfigStatus())) {
            current.setConfigStatus(STATUS_ROLLED_BACK);
            current.setExpireTime(now);
            current.setRemark(appendRemark(current.getRemark(), "ROLLBACK:" + operatorId + ":" + reason));
            current.setUpdateTime(now);
            riskConfigMapper.updateById(current);
        }
        target.setConfigStatus(STATUS_ACTIVE);
        target.setExpireTime(null);
        target.setUpdateTime(now);
        riskConfigMapper.updateById(target);
        CreditProduct product = productMapper.selectById(current.getProductId());
        if (product != null) {
            product.setCurrentRiskConfigId(target.getRiskConfigId());
            product.setUpdateTime(now);
            productMapper.updateById(product);
        }
        return detail(target.getRiskConfigId());
    }

    private CreditProductRiskConfig requireConfig(Long riskConfigId) {
        CreditProductRiskConfig config = riskConfigId == null ? null : riskConfigMapper.selectById(riskConfigId);
        if (config == null) {
            throw new ServiceException("产品风险配置版本不存在: " + riskConfigId);
        }
        return config;
    }

    private void normalizeAndValidate(CreditProductRiskConfigBo bo) {
        if (bo.getMinInterestRate() == null || bo.getMaxInterestRate() == null) {
            throw new ServiceException("风险定价区间上下限不能为空");
        }
        if (negative(bo.getMinInterestRate()) || negative(bo.getMaxInterestRate())
            || bo.getMinInterestRate().compareTo(bo.getMaxInterestRate()) > 0) {
            throw new ServiceException("风险定价区间配置非法");
        }
        if (bo.getBaseRate() != null && (negative(bo.getBaseRate())
            || bo.getBaseRate().compareTo(bo.getMinInterestRate()) < 0
            || bo.getBaseRate().compareTo(bo.getMaxInterestRate()) > 0)) {
            throw new ServiceException("基础利率必须位于风险定价区间内");
        }
        if (bo.getRiskPremiumCap() != null && negative(bo.getRiskPremiumCap())) {
            throw new ServiceException("风险溢价上限不能为负数");
        }
        validateGradeRates(bo.getRiskGradeRatesJson(), bo.getMinInterestRate(), bo.getMaxInterestRate());
        if (bo.getMinAmount() == null || bo.getMaxAmount() == null || negative(bo.getMinAmount())
            || bo.getMaxAmount().signum() <= 0 || bo.getMinAmount().compareTo(bo.getMaxAmount()) > 0) {
            throw new ServiceException("产品风险额度区间配置非法");
        }
        if (bo.getTrialMinAmount() != null && (bo.getTrialMinAmount().signum() <= 0
            || bo.getTrialMinAmount().compareTo(bo.getMaxAmount()) > 0)) {
            throw new ServiceException("低额试放金额区间配置非法");
        }
        validateTermOptions(bo.getTermOptionsJson());
        if (bo.getMinDownPaymentRate() != null
            && (negative(bo.getMinDownPaymentRate()) || bo.getMinDownPaymentRate().compareTo(BigDecimal.ONE) > 0)) {
            throw new ServiceException("最低首付比例必须在0到1之间");
        }
        if (bo.getMaxDtiRate() != null
            && (bo.getMaxDtiRate().signum() <= 0 || bo.getMaxDtiRate().compareTo(BigDecimal.ONE) > 0)) {
            throw new ServiceException("月供收入比上限必须在0到1之间");
        }
        if (StringUtils.isNotBlank(bo.getAutoEffectiveFlag())
            && !"Y".equalsIgnoreCase(bo.getAutoEffectiveFlag()) && !"N".equalsIgnoreCase(bo.getAutoEffectiveFlag())) {
            throw new ServiceException("自动生效授权只能为Y或N");
        }
        if (bo.getEffectiveTime() != null && bo.getExpireTime() != null
            && !bo.getExpireTime().isAfter(bo.getEffectiveTime())) {
            throw new ServiceException("配置失效时间必须晚于生效时间");
        }
    }

    private void validateGradeRates(String gradeRatesJson, BigDecimal minRate, BigDecimal maxRate) {
        if (StringUtils.isBlank(gradeRatesJson)) {
            return;
        }
        Map<String, Object> grades;
        try {
            grades = jsonMapper.readValue(gradeRatesJson, new TypeReference<>() {
            });
        } catch (RuntimeException exception) {
            throw new ServiceException("风险等级利率档位JSON格式非法", exception);
        }
        if (grades == null || grades.isEmpty()) {
            throw new ServiceException("风险等级利率档位不能为空JSON");
        }
        for (Map.Entry<String, Object> entry : grades.entrySet()) {
            if (StringUtils.isBlank(entry.getKey()) || entry.getValue() == null) {
                throw new ServiceException("风险等级利率档位存在空项");
            }
            try {
                BigDecimal rate = new BigDecimal(entry.getValue().toString());
                if (rate.compareTo(minRate) < 0 || rate.compareTo(maxRate) > 0) {
                    throw new ServiceException("风险等级利率档位超出允许区间: " + entry.getKey());
                }
            } catch (NumberFormatException exception) {
                throw new ServiceException("风险等级利率档位必须为数值: " + entry.getKey(), exception);
            }
        }
    }

    private void validateTermOptions(String termOptionsJson) {
        if (StringUtils.isBlank(termOptionsJson)) {
            return;
        }
        List<Integer> terms;
        try {
            terms = jsonMapper.readValue(termOptionsJson, new TypeReference<>() {
            });
        } catch (RuntimeException exception) {
            throw new ServiceException("允许期限档位JSON格式非法", exception);
        }
        if (terms == null || terms.isEmpty() || terms.stream().anyMatch(term -> term == null || term <= 0)) {
            throw new ServiceException("允许期限档位必须为正整数数组");
        }
    }

    private void copyConfig(CreditProductRiskConfigBo bo, CreditProductRiskConfig config) {
        config.setBaseRate(bo.getBaseRate());
        config.setMinInterestRate(bo.getMinInterestRate());
        config.setMaxInterestRate(bo.getMaxInterestRate());
        config.setRiskPremiumCap(bo.getRiskPremiumCap());
        config.setRiskGradeRatesJson(bo.getRiskGradeRatesJson());
        if (StringUtils.isNotBlank(bo.getCatCalcVersion())) {
            config.setCatCalcVersion(bo.getCatCalcVersion());
        }
        config.setMinAmount(bo.getMinAmount());
        config.setMaxAmount(bo.getMaxAmount());
        config.setTrialMinAmount(bo.getTrialMinAmount());
        config.setTermOptionsJson(bo.getTermOptionsJson());
        config.setMinDownPaymentRate(bo.getMinDownPaymentRate());
        config.setMaxDtiRate(bo.getMaxDtiRate());
        if (StringUtils.isNotBlank(bo.getAutoEffectiveFlag())) {
            config.setAutoEffectiveFlag(bo.getAutoEffectiveFlag());
        }
        if (bo.getEffectiveTime() != null) {
            config.setEffectiveTime(bo.getEffectiveTime());
        }
        if (bo.getExpireTime() != null) {
            config.setExpireTime(bo.getExpireTime());
        }
        if (bo.getRemark() != null) {
            config.setRemark(bo.getRemark());
        }
    }

    private String buildChangeSummary(CreditProductRiskConfig previous, CreditProductRiskConfig next,
                                      String explicitSummary) {
        Map<String, Object> changes = new LinkedHashMap<>();
        if (previous == null) {
            changes.put("initial", true);
        } else {
            compare(changes, "baseRate", previous.getBaseRate(), next.getBaseRate());
            compare(changes, "minInterestRate", previous.getMinInterestRate(), next.getMinInterestRate());
            compare(changes, "maxInterestRate", previous.getMaxInterestRate(), next.getMaxInterestRate());
            compare(changes, "riskPremiumCap", previous.getRiskPremiumCap(), next.getRiskPremiumCap());
            compare(changes, "riskGradeRatesJson", previous.getRiskGradeRatesJson(), next.getRiskGradeRatesJson());
            compare(changes, "minAmount", previous.getMinAmount(), next.getMinAmount());
            compare(changes, "maxAmount", previous.getMaxAmount(), next.getMaxAmount());
            compare(changes, "trialMinAmount", previous.getTrialMinAmount(), next.getTrialMinAmount());
            compare(changes, "termOptionsJson", previous.getTermOptionsJson(), next.getTermOptionsJson());
            compare(changes, "minDownPaymentRate", previous.getMinDownPaymentRate(),
                next.getMinDownPaymentRate());
            compare(changes, "maxDtiRate", previous.getMaxDtiRate(), next.getMaxDtiRate());
            compare(changes, "autoEffectiveFlag", previous.getAutoEffectiveFlag(), next.getAutoEffectiveFlag());
        }
        String summary = "配置变更:" + jsonMapper.writeValueAsString(changes);
        if (StringUtils.isNotBlank(explicitSummary)) {
            summary = explicitSummary + "|" + summary;
        }
        return truncate(summary, 1000);
    }

    private void compare(Map<String, Object> changes, String field, Object oldValue, Object newValue) {
        if (!Objects.equals(oldValue, newValue)) {
            Map<String, Object> pair = new LinkedHashMap<>();
            pair.put("from", oldValue);
            pair.put("to", newValue);
            changes.put(field, pair);
        }
    }

    private String hash(CreditProductRiskConfig config) {
        Map<String, Object> canonical = new LinkedHashMap<>();
        canonical.put("productId", config.getProductId());
        canonical.put("versionNo", config.getVersionNo());
        canonical.put("baseRate", config.getBaseRate());
        canonical.put("minInterestRate", config.getMinInterestRate());
        canonical.put("maxInterestRate", config.getMaxInterestRate());
        canonical.put("riskPremiumCap", config.getRiskPremiumCap());
        canonical.put("riskGradeRatesJson", config.getRiskGradeRatesJson());
        canonical.put("catCalcVersion", config.getCatCalcVersion());
        canonical.put("minAmount", config.getMinAmount());
        canonical.put("maxAmount", config.getMaxAmount());
        canonical.put("trialMinAmount", config.getTrialMinAmount());
        canonical.put("termOptionsJson", config.getTermOptionsJson());
        canonical.put("minDownPaymentRate", config.getMinDownPaymentRate());
        canonical.put("maxDtiRate", config.getMaxDtiRate());
        canonical.put("autoEffectiveFlag", config.getAutoEffectiveFlag());
        canonical.put("effectiveTime", config.getEffectiveTime() == null ? null : config.getEffectiveTime().toString());
        canonical.put("expireTime", config.getExpireTime() == null ? null : config.getExpireTime().toString());
        return DigestUtil.sha256Hex(jsonMapper.writeValueAsString(canonical));
    }

    private String appendRemark(String remark, String addition) {
        String base = StringUtils.blankToDefault(remark, "");
        if (StringUtils.isBlank(addition)) {
            return base;
        }
        return truncate(base.isBlank() ? addition : base + ";" + addition, 500);
    }

    private boolean negative(BigDecimal value) {
        return value != null && value.signum() < 0;
    }

    private String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
