package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskListInstitutionDim;
import com.folypay.risk.domain.RiskListProductDim;
import com.folypay.risk.mapper.RiskListInstitutionDimMapper;
import com.folypay.risk.mapper.RiskListProductDimMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 名单机构/产品维表维护、历史版本保留与产品相似度计算。
 */
@RequiredArgsConstructor
@Service
public class RiskListDimensionService {

    private static final String HISTORY_MARK = "#HIST#";

    private static final BigDecimal UNKNOWN_SIMILARITY = new BigDecimal("0.350000");

    private static final BigDecimal DEFAULT_CREDIBILITY = new BigDecimal("1.000000");

    private static final Map<String, BigDecimal> TYPE_SIMILARITY = Map.ofEntries(
        Map.entry("CASH|SHORT_LOAN", new BigDecimal("0.80")),
        Map.entry("CASH|INSTALLMENT", new BigDecimal("0.55")),
        Map.entry("SHORT_LOAN|INSTALLMENT", new BigDecimal("0.60")),
        Map.entry("CREDIT_CARD|REVOLVING", new BigDecimal("0.75")),
        Map.entry("CREDIT_CARD|INSTALLMENT", new BigDecimal("0.45")),
        Map.entry("REVOLVING|INSTALLMENT", new BigDecimal("0.40")));

    private final RiskListInstitutionDimMapper institutionDimMapper;
    private final RiskListProductDimMapper productDimMapper;

    /**
     * 新增或更新机构维表；同编码更新会归档旧版本并递增版本号。
     */
    @Transactional(rollbackFor = Exception.class)
    public RiskListInstitutionDim saveInstitution(RiskListInstitutionDim input) {
        if (input == null) {
            throw new ServiceException("机构维度不能为空");
        }
        validateInstitution(input);
        String code = input.getInstitutionCode().trim();
        RiskListInstitutionDim existing = institutionDimMapper.selectByCode(code);
        LocalDateTime now = LocalDateTime.now();
        input.setInstitutionCode(code);
        input.setInstitutionLevel(StringUtils.blankToDefault(input.getInstitutionLevel(), "UNKNOWN")
            .toUpperCase(Locale.ROOT));
        input.setInstitutionType(StringUtils.blankToDefault(input.getInstitutionType(), "UNKNOWN")
            .toUpperCase(Locale.ROOT));
        input.setCountryCode(StringUtils.blankToDefault(input.getCountryCode(), "MX").toUpperCase(Locale.ROOT));
        input.setCredibilityScore((input.getCredibilityScore() == null ? DEFAULT_CREDIBILITY
            : input.getCredibilityScore()).setScale(6, RoundingMode.HALF_UP));
        input.setDimStatus(StringUtils.blankToDefault(input.getDimStatus(), "ACTIVE").toUpperCase(Locale.ROOT));
        if (input.getEffectiveTime() == null) {
            input.setEffectiveTime(now);
        }
        if (input.getExpireTime() != null && !input.getExpireTime().isAfter(input.getEffectiveTime())) {
            throw new ServiceException("机构维度失效时间必须晚于生效时间");
        }
        int version = 1;
        if (existing != null) {
            version = (existing.getVersionNo() == null ? 1 : existing.getVersionNo()) + 1;
            archiveInstitution(existing, now);
        }
        input.setInstitutionId(IdWorker.getId());
        input.setVersionNo(version);
        input.setCreateTime(now);
        input.setUpdateTime(now);
        input.setDelFlag("0");
        if (institutionDimMapper.insert(input) <= 0) {
            throw new ServiceException("机构维度保存失败");
        }
        return input;
    }

    /**
     * 新增或更新产品维表；同编码更新会归档旧版本并递增版本号。
     */
    @Transactional(rollbackFor = Exception.class)
    public RiskListProductDim saveProduct(RiskListProductDim input) {
        if (input == null) {
            throw new ServiceException("产品维度不能为空");
        }
        validateProduct(input);
        String code = input.getProductCode().trim();
        RiskListProductDim existing = productDimMapper.selectByCode(code);
        LocalDateTime now = LocalDateTime.now();
        input.setProductCode(code);
        input.setProductType(StringUtils.blankToDefault(input.getProductType(), "UNKNOWN").toUpperCase(Locale.ROOT));
        input.setCountryCode(StringUtils.blankToDefault(input.getCountryCode(), "MX").toUpperCase(Locale.ROOT));
        input.setDimStatus(StringUtils.blankToDefault(input.getDimStatus(), "ACTIVE").toUpperCase(Locale.ROOT));
        input.setTermMin(input.getTermMin() == null ? 0 : input.getTermMin());
        input.setTermMax(input.getTermMax() == null ? 0 : input.getTermMax());
        input.setInstallmentCount(input.getInstallmentCount() == null ? 0 : input.getInstallmentCount());
        if (input.getTermMin() < 0 || input.getTermMax() < input.getTermMin()) {
            throw new ServiceException("产品期限区间不合法");
        }
        if (input.getInstallmentCount() < 0) {
            throw new ServiceException("产品期数不能为负数");
        }
        if (input.getEffectiveTime() == null) {
            input.setEffectiveTime(now);
        }
        if (input.getExpireTime() != null && !input.getExpireTime().isAfter(input.getEffectiveTime())) {
            throw new ServiceException("产品维度失效时间必须晚于生效时间");
        }
        int version = 1;
        if (existing != null) {
            version = (existing.getVersionNo() == null ? 1 : existing.getVersionNo()) + 1;
            archiveProduct(existing, now);
        }
        input.setProductDimId(IdWorker.getId());
        input.setVersionNo(version);
        input.setCreateTime(now);
        input.setUpdateTime(now);
        input.setDelFlag("0");
        if (productDimMapper.insert(input) <= 0) {
            throw new ServiceException("产品维度保存失败");
        }
        return input;
    }

    /**
     * 批量导入机构维度。
     */
    @Transactional(rollbackFor = Exception.class)
    public int importInstitutions(List<RiskListInstitutionDim> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (RiskListInstitutionDim row : rows) {
            saveInstitution(row);
            count++;
        }
        return count;
    }

    /**
     * 批量导入产品维度。
     */
    @Transactional(rollbackFor = Exception.class)
    public int importProducts(List<RiskListProductDim> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (RiskListProductDim row : rows) {
            saveProduct(row);
            count++;
        }
        return count;
    }

    public RiskListInstitutionDim institutionByCode(String code) {
        return StringUtils.isBlank(code) ? null : institutionDimMapper.selectByCode(code.trim());
    }

    public RiskListProductDim productByCode(String code) {
        return StringUtils.isBlank(code) ? null : productDimMapper.selectByCode(code.trim());
    }

    public List<RiskListInstitutionDim> institutionHistory(String code) {
        return StringUtils.isBlank(code) ? List.of() : institutionDimMapper.selectHistory(code.trim());
    }

    public List<RiskListProductDim> productHistory(String code) {
        return StringUtils.isBlank(code) ? List.of() : productDimMapper.selectHistory(code.trim());
    }

    /**
     * 按产品编码计算当前产品与名单命中产品的相似度，未知产品按低权重处理。
     */
    public BigDecimal productSimilarity(String currentProductCode, String hitProductCode) {
        if (StringUtils.isBlank(currentProductCode) || StringUtils.isBlank(hitProductCode)) {
            return UNKNOWN_SIMILARITY;
        }
        if (currentProductCode.trim().equalsIgnoreCase(hitProductCode.trim())) {
            return BigDecimal.ONE.setScale(6, RoundingMode.HALF_UP);
        }
        RiskListProductDim current = productDimMapper.selectByCode(currentProductCode.trim());
        RiskListProductDim hit = productDimMapper.selectByCode(hitProductCode.trim());
        return similarity(current, hit);
    }

    /**
     * 产品相似度 = 50% 类型相似 + 30% 期限区间交并比 + 20% 期数相似。
     */
    public BigDecimal similarity(RiskListProductDim current, RiskListProductDim hit) {
        if (current == null || hit == null) {
            return UNKNOWN_SIMILARITY;
        }
        if (StringUtils.isNotBlank(current.getProductCode()) && StringUtils.isNotBlank(hit.getProductCode())
            && current.getProductCode().equalsIgnoreCase(hit.getProductCode())) {
            return BigDecimal.ONE.setScale(6, RoundingMode.HALF_UP);
        }
        BigDecimal typeScore = typeSimilarity(current.getProductType(), hit.getProductType());
        BigDecimal termScore = termSimilarity(current, hit);
        BigDecimal installmentScore = installmentSimilarity(current.getInstallmentCount(), hit.getInstallmentCount());
        BigDecimal combined = typeScore.multiply(new BigDecimal("0.50"))
            .add(termScore.multiply(new BigDecimal("0.30")))
            .add(installmentScore.multiply(new BigDecimal("0.20")));
        return combined.setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal typeSimilarity(String left, String right) {
        String a = StringUtils.blankToDefault(left, "UNKNOWN").trim().toUpperCase(Locale.ROOT);
        String b = StringUtils.blankToDefault(right, "UNKNOWN").trim().toUpperCase(Locale.ROOT);
        if (a.equals(b)) {
            return BigDecimal.ONE;
        }
        if ("UNKNOWN".equals(a) || "UNKNOWN".equals(b)) {
            return new BigDecimal("0.25");
        }
        BigDecimal direct = TYPE_SIMILARITY.get(a + "|" + b);
        if (direct != null) {
            return direct;
        }
        BigDecimal reverse = TYPE_SIMILARITY.get(b + "|" + a);
        return reverse != null ? reverse : new BigDecimal("0.25");
    }

    private BigDecimal termSimilarity(RiskListProductDim current, RiskListProductDim hit) {
        int currentMin = current.getTermMin() == null ? 0 : current.getTermMin();
        int currentMax = current.getTermMax() == null ? 0 : current.getTermMax();
        int hitMin = hit.getTermMin() == null ? 0 : hit.getTermMin();
        int hitMax = hit.getTermMax() == null ? 0 : hit.getTermMax();
        if (currentMax <= 0 && hitMax <= 0) {
            return new BigDecimal("0.60");
        }
        if (currentMax <= 0 || hitMax <= 0) {
            return new BigDecimal("0.40");
        }
        int low = Math.max(currentMin, hitMin);
        int high = Math.min(currentMax, hitMax);
        int overlap = Math.max(0, high - low);
        int union = Math.max(currentMax, hitMax) - Math.min(currentMin, hitMin);
        if (union <= 0) {
            return BigDecimal.ONE;
        }
        if (overlap > 0) {
            return BigDecimal.valueOf(overlap).divide(BigDecimal.valueOf(union), 6, RoundingMode.HALF_UP);
        }
        int gap = low - high;
        int maxTerm = Math.max(currentMax, hitMax);
        BigDecimal score = BigDecimal.ONE.subtract(BigDecimal.valueOf(gap)
            .divide(BigDecimal.valueOf(Math.max(maxTerm, 1)), 6, RoundingMode.HALF_UP));
        return score.max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal installmentSimilarity(Integer left, Integer right) {
        int a = left == null ? 0 : left;
        int b = right == null ? 0 : right;
        if (a <= 0 && b <= 0) {
            return new BigDecimal("0.60");
        }
        if (a <= 0 || b <= 0) {
            return new BigDecimal("0.40");
        }
        int max = Math.max(a, b);
        return BigDecimal.ONE.subtract(BigDecimal.valueOf(Math.abs(a - b))
            .divide(BigDecimal.valueOf(max), 6, RoundingMode.HALF_UP)).setScale(6, RoundingMode.HALF_UP);
    }

    private void archiveInstitution(RiskListInstitutionDim existing, LocalDateTime now) {
        existing.setInstitutionCode(archiveCode(existing.getInstitutionCode(), existing.getVersionNo()));
        existing.setDimStatus("INACTIVE");
        existing.setExpireTime(now);
        existing.setUpdateTime(now);
        if (institutionDimMapper.updateById(existing) <= 0) {
            throw new ServiceException("机构维度历史版本归档失败");
        }
    }

    private void archiveProduct(RiskListProductDim existing, LocalDateTime now) {
        existing.setProductCode(archiveCode(existing.getProductCode(), existing.getVersionNo()));
        existing.setDimStatus("INACTIVE");
        existing.setExpireTime(now);
        existing.setUpdateTime(now);
        if (productDimMapper.updateById(existing) <= 0) {
            throw new ServiceException("产品维度历史版本归档失败");
        }
    }

    private String archiveCode(String code, Integer version) {
        String suffix = HISTORY_MARK + (version == null ? 1 : version);
        int maxBase = Math.max(1, 64 - suffix.length());
        String base = code.length() > maxBase ? code.substring(0, maxBase) : code;
        return base + suffix;
    }

    private void validateInstitution(RiskListInstitutionDim dim) {
        if (StringUtils.isBlank(dim.getInstitutionCode()) || StringUtils.isBlank(dim.getInstitutionName())) {
            throw new ServiceException("机构编码与名称不能为空");
        }
        if (dim.getCredibilityScore() != null
            && (dim.getCredibilityScore().compareTo(BigDecimal.ZERO) < 0
            || dim.getCredibilityScore().compareTo(BigDecimal.ONE) > 0)) {
            throw new ServiceException("机构可信度必须在 0 到 1 之间");
        }
    }

    private void validateProduct(RiskListProductDim dim) {
        if (StringUtils.isBlank(dim.getProductCode())) {
            throw new ServiceException("产品编码不能为空");
        }
    }
}
