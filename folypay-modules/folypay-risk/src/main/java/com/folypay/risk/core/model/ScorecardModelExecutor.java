package com.folypay.risk.core.model;

import com.folypay.common.encrypt.utils.EncryptUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 配置化评分卡执行器。分数公式为基准分加各变量的分箱得分乘权重，
 * 数值区间采用下界包含、上界不包含的固定语义。
 */
public final class ScorecardModelExecutor implements ModelExecutor {

    public static final String MODEL_TYPE = "SCORECARD";
    private static final String MISSING_BIN = "MISSING";

    private final JsonMapper jsonMapper;

    public ScorecardModelExecutor() {
        this(JsonMapper.builder().build());
    }

    public ScorecardModelExecutor(JsonMapper jsonMapper) {
        if (jsonMapper == null) {
            throw new IllegalArgumentException("jsonMapper 不能为 null");
        }
        this.jsonMapper = jsonMapper;
    }

    @Override
    public String supportedModelType() {
        return MODEL_TYPE;
    }

    @Override
    public ModelExecutionResult execute(ModelExecutionRequest request) {
        ModelMetadata metadata = validateRequest(request);
        String artifactContent = request.artifactContent();
        String actualHash = EncryptUtils.encryptBySha256(artifactContent);
        if (!metadata.artifactHash().trim().equalsIgnoreCase(actualHash)) {
            throw new ModelExecutionException("模型制品哈希不匹配，拒绝执行: " + metadata.modelCode());
        }

        ScorecardDefinition definition = parseDefinition(artifactContent);
        RoundingMode roundingMode = validateDefinition(definition);
        BigDecimal total = definition.baseScore();
        List<ModelContribution> contributions = new ArrayList<>(definition.variables().size());
        Set<String> reasonCodes = new LinkedHashSet<>();

        for (VariableDefinition variable : definition.variables()) {
            VariableEvaluation evaluation = evaluateVariable(variable, request.inputs());
            BigDecimal contribution = evaluation.binScore().multiply(variable.weight());
            total = total.add(contribution);
            if (evaluation.missing()) {
                addReason(reasonCodes, variable.missing().reasonCode());
            }
            addReason(reasonCodes, evaluation.reasonCode());
            String contributionReason = evaluation.missing() && hasText(variable.missing().reasonCode())
                ? variable.missing().reasonCode() : evaluation.reasonCode();
            contributions.add(new ModelContribution(variable.code(), evaluation.binCode(),
                evaluation.binScore(), variable.weight(), contribution, contributionReason,
                evaluation.missing()));
        }

        BigDecimal score = total.setScale(definition.scale(), roundingMode);
        String grade = selectGrade(definition.grades(), score);
        return new ModelExecutionResult(metadata, score, grade, List.copyOf(reasonCodes), contributions);
    }

    private ModelMetadata validateRequest(ModelExecutionRequest request) {
        if (request == null) {
            throw new ModelExecutionException("模型执行请求不能为 null");
        }
        ModelMetadata metadata = request.metadata();
        if (metadata == null) {
            throw new ModelExecutionException("模型元数据不能为 null");
        }
        requireText(metadata.modelCode(), "模型编码");
        String modelType = requireText(metadata.modelType(), "模型类型");
        requireText(metadata.modelVersion(), "模型版本");
        requireText(metadata.variableSetCode(), "变量集编码");
        requireText(metadata.variableSetVersion(), "变量集版本");
        String artifactHash = requireText(metadata.artifactHash(), "模型制品哈希");
        if (!MODEL_TYPE.equalsIgnoreCase(modelType)) {
            throw new ModelExecutionException("模型类型不受支持: " + modelType);
        }
        if (!artifactHash.matches("(?i)[0-9a-f]{64}")) {
            throw new ModelExecutionException("模型制品哈希必须为 64 位 SHA-256 十六进制值");
        }
        if (!metadata.approved()) {
            throw new ModelExecutionException("模型版本尚未批准，拒绝执行: " + metadata.modelCode());
        }
        if (!hasText(request.artifactContent())) {
            throw new ModelExecutionException("模型制品内容不能为空");
        }
        if (request.inputs() == null) {
            throw new ModelExecutionException("模型输入 Map 不能为 null");
        }
        return metadata;
    }

    private ScorecardDefinition parseDefinition(String artifactContent) {
        try {
            ScorecardDefinition definition = jsonMapper.readValue(artifactContent, ScorecardDefinition.class);
            if (definition == null) {
                throw new ModelConfigurationException("评分卡制品不能为 null");
            }
            return definition;
        } catch (ModelConfigurationException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new ModelConfigurationException("评分卡制品 JSON 解析失败", ex);
        }
    }

    private RoundingMode validateDefinition(ScorecardDefinition definition) {
        if (definition.baseScore() == null) {
            throw new ModelConfigurationException("评分卡基准分不能为空");
        }
        if (definition.scale() == null || definition.scale() < 0) {
            throw new ModelConfigurationException("评分卡 scale 必须为大于等于零的整数");
        }
        if (!hasText(definition.roundingMode())) {
            throw new ModelConfigurationException("评分卡 roundingMode 不能为空");
        }
        RoundingMode roundingMode;
        try {
            roundingMode = RoundingMode.valueOf(definition.roundingMode().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ModelConfigurationException("评分卡 roundingMode 非法: " + definition.roundingMode(), ex);
        }
        validateVariables(definition.variables());
        validateGrades(definition.grades());
        return roundingMode;
    }

    private void validateVariables(List<VariableDefinition> variables) {
        if (variables == null || variables.isEmpty()) {
            throw new ModelConfigurationException("评分卡至少需要一个变量");
        }
        Set<String> variableCodes = new HashSet<>();
        for (VariableDefinition variable : variables) {
            if (variable == null) {
                throw new ModelConfigurationException("评分卡变量不能为 null");
            }
            String code = requireConfigurationText(variable.code(), "评分卡变量编码");
            if (!variableCodes.add(code)) {
                throw new ModelConfigurationException("评分卡变量编码重复: " + code);
            }
            if (variable.weight() == null) {
                throw new ModelConfigurationException("评分卡变量权重不能为空: " + code);
            }
            validateMissing(variable.missing(), code);
            validateBins(variable.bins(), code);
        }
    }

    private void validateMissing(MissingDefinition missing, String variableCode) {
        if (missing == null) {
            throw new ModelConfigurationException("变量必须显式配置缺失处理: " + variableCode);
        }
        MissingAction action = MissingAction.from(missing.action(), variableCode);
        if (action == MissingAction.USE_DEFAULT && missing.value() == null) {
            throw new ModelConfigurationException("USE_DEFAULT 必须配置缺失默认值: " + variableCode);
        }
        if (action == MissingAction.USE_SCORE && missing.score() == null) {
            throw new ModelConfigurationException("USE_SCORE 必须配置缺失得分: " + variableCode);
        }
        if (action != MissingAction.USE_DEFAULT && missing.value() != null) {
            throw new ModelConfigurationException("仅 USE_DEFAULT 允许配置缺失默认值: " + variableCode);
        }
        if (action != MissingAction.USE_SCORE && missing.score() != null) {
            throw new ModelConfigurationException("仅 USE_SCORE 允许配置缺失得分: " + variableCode);
        }
    }

    private void validateBins(List<BinDefinition> bins, String variableCode) {
        if (bins == null || bins.isEmpty()) {
            throw new ModelConfigurationException("评分卡变量至少需要一个分箱: " + variableCode);
        }
        Boolean numeric = null;
        Set<String> binCodes = new HashSet<>();
        Set<String> categoricalValues = new HashSet<>();
        List<BinDefinition> numericBins = new ArrayList<>();
        for (BinDefinition bin : bins) {
            if (bin == null) {
                throw new ModelConfigurationException("评分卡分箱不能为 null: " + variableCode);
            }
            String binCode = requireConfigurationText(bin.code(), "分箱编码");
            if (!binCodes.add(binCode)) {
                throw new ModelConfigurationException("变量分箱编码重复: " + variableCode + "." + binCode);
            }
            if (bin.score() == null) {
                throw new ModelConfigurationException("分箱得分不能为空: " + variableCode + "." + binCode);
            }
            if (bin.values() != null && bin.values().isEmpty()) {
                throw new ModelConfigurationException("分箱 values 配置后不能为空: " + variableCode + "." + binCode);
            }
            boolean hasValues = bin.values() != null;
            boolean hasRange = bin.lower() != null || bin.upper() != null;
            if (hasValues == hasRange) {
                throw new ModelConfigurationException("分箱必须且只能配置 values 或数值区间: "
                    + variableCode + "." + binCode);
            }
            if (numeric == null) {
                numeric = hasRange;
            } else if (numeric != hasRange) {
                throw new ModelConfigurationException("同一变量不能混用枚举分箱和数值区间: " + variableCode);
            }
            if (hasRange) {
                if (bin.lower() != null && bin.upper() != null && bin.lower().compareTo(bin.upper()) >= 0) {
                    throw new ModelConfigurationException("分箱下界必须小于上界: " + variableCode + "." + binCode);
                }
                numericBins.add(bin);
            } else {
                for (String value : bin.values()) {
                    if (!hasText(value) || !categoricalValues.add(value)) {
                        throw new ModelConfigurationException("分箱枚举值为空或重复: " + variableCode + "." + binCode);
                    }
                }
            }
        }
        if (!numericBins.isEmpty()) {
            validateNoNumericOverlap(numericBins, variableCode);
        }
    }

    private void validateNoNumericOverlap(List<BinDefinition> bins, String variableCode) {
        List<BinDefinition> sorted = new ArrayList<>(bins);
        sorted.sort(Comparator.comparing(BinDefinition::lower,
            Comparator.nullsFirst(BigDecimal::compareTo)));
        for (int index = 1; index < sorted.size(); index++) {
            BinDefinition previous = sorted.get(index - 1);
            BinDefinition current = sorted.get(index);
            if (previous.upper() == null || current.lower() == null
                || current.lower().compareTo(previous.upper()) < 0) {
                throw new ModelConfigurationException("变量数值分箱存在重叠: " + variableCode);
            }
        }
    }

    private void validateGrades(List<GradeDefinition> grades) {
        if (grades == null || grades.isEmpty()) {
            throw new ModelConfigurationException("评分卡至少需要一个等级区间");
        }
        Set<String> gradeNames = new HashSet<>();
        List<GradeDefinition> sorted = new ArrayList<>(grades);
        for (GradeDefinition grade : grades) {
            if (grade == null) {
                throw new ModelConfigurationException("评分卡等级不能为 null");
            }
            String name = requireConfigurationText(grade.grade(), "等级编码");
            if (!gradeNames.add(name)) {
                throw new ModelConfigurationException("等级编码重复: " + name);
            }
            if (grade.lower() == null && grade.upper() == null) {
                throw new ModelConfigurationException("等级区间至少需要一个边界: " + name);
            }
            if (grade.lower() != null && grade.upper() != null
                && grade.lower().compareTo(grade.upper()) >= 0) {
                throw new ModelConfigurationException("等级下界必须小于上界: " + name);
            }
        }
        sorted.sort(Comparator.comparing(GradeDefinition::lower,
            Comparator.nullsFirst(BigDecimal::compareTo)));
        for (int index = 1; index < sorted.size(); index++) {
            GradeDefinition previous = sorted.get(index - 1);
            GradeDefinition current = sorted.get(index);
            if (previous.upper() == null || current.lower() == null
                || current.lower().compareTo(previous.upper()) < 0) {
                throw new ModelConfigurationException("等级数值区间存在重叠");
            }
        }
    }

    private VariableEvaluation evaluateVariable(VariableDefinition variable, Map<String, ?> inputs) {
        Object value = inputs.get(variable.code());
        if (!inputs.containsKey(variable.code()) || value == null) {
            return evaluateMissing(variable);
        }
        BinDefinition bin = selectBin(variable, value);
        return new VariableEvaluation(bin.code(), bin.score(), bin.reasonCode(), false);
    }

    private VariableEvaluation evaluateMissing(VariableDefinition variable) {
        MissingDefinition missing = variable.missing();
        return switch (MissingAction.from(missing.action(), variable.code())) {
            case FAIL -> throw new ModelExecutionException("变量缺失且配置为 FAIL: " + variable.code());
            case USE_DEFAULT -> {
                BinDefinition bin = selectBin(variable, missing.value());
                yield new VariableEvaluation(bin.code(), bin.score(), bin.reasonCode(), true);
            }
            case USE_SCORE -> new VariableEvaluation(MISSING_BIN, missing.score(), null, true);
        };
    }

    private BinDefinition selectBin(VariableDefinition variable, Object value) {
        boolean numeric = variable.bins().get(0).values() == null;
        Object comparisonValue = numeric ? toDecimal(value, variable.code()) : toCategorical(value, variable.code());
        for (BinDefinition bin : variable.bins()) {
            if (numeric) {
                BigDecimal decimal = (BigDecimal) comparisonValue;
                if ((bin.lower() == null || decimal.compareTo(bin.lower()) >= 0)
                    && (bin.upper() == null || decimal.compareTo(bin.upper()) < 0)) {
                    return bin;
                }
            } else if (bin.values().contains(comparisonValue)) {
                return bin;
            }
        }
        throw new ModelExecutionException("变量值未命中任何分箱: " + variable.code());
    }

    private BigDecimal toDecimal(Object value, String variableCode) {
        try {
            if (value instanceof BigDecimal decimal) {
                return decimal;
            }
            if (value instanceof BigInteger integer) {
                return new BigDecimal(integer);
            }
            if (value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long) {
                return BigDecimal.valueOf(((Number) value).longValue());
            }
            if (value instanceof String text) {
                return new BigDecimal(text.trim());
            }
            if (value instanceof Float || value instanceof Double) {
                throw new ModelExecutionException("变量不接受二进制浮点数，请使用 BigDecimal 或十进制字符串: "
                    + variableCode);
            }
        } catch (NumberFormatException ex) {
            throw new ModelExecutionException("变量值不是合法十进制数: " + variableCode, ex);
        }
        throw new ModelExecutionException("变量值不是支持的数值类型: " + variableCode);
    }

    private String toCategorical(Object value, String variableCode) {
        if (value instanceof CharSequence text) {
            return text.toString();
        }
        throw new ModelExecutionException("枚举分箱变量必须使用字符串值: " + variableCode);
    }

    private String selectGrade(List<GradeDefinition> grades, BigDecimal score) {
        for (GradeDefinition grade : grades) {
            if ((grade.lower() == null || score.compareTo(grade.lower()) >= 0)
                && (grade.upper() == null || score.compareTo(grade.upper()) < 0)) {
                return grade.grade();
            }
        }
        throw new ModelConfigurationException("最终分数未命中任何等级区间: " + score);
    }

    private void addReason(Set<String> reasonCodes, String reasonCode) {
        if (hasText(reasonCode)) {
            reasonCodes.add(reasonCode);
        }
    }

    private String requireText(String value, String fieldName) {
        if (!hasText(value)) {
            throw new ModelExecutionException(fieldName + "不能为空");
        }
        return value.trim();
    }

    private String requireConfigurationText(String value, String fieldName) {
        if (!hasText(value)) {
            throw new ModelConfigurationException(fieldName + "不能为空");
        }
        return value.trim();
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private enum MissingAction {
        FAIL,
        USE_DEFAULT,
        USE_SCORE;

        private static MissingAction from(String value, String variableCode) {
            if (value == null || value.isBlank()) {
                throw new ModelConfigurationException("变量缺失处理 action 不能为空: " + variableCode);
            }
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new ModelConfigurationException("变量缺失处理 action 非法: " + variableCode, ex);
            }
        }
    }

    private record VariableEvaluation(
        String binCode,
        BigDecimal binScore,
        String reasonCode,
        boolean missing
    ) {
    }

    private record ScorecardDefinition(
        BigDecimal baseScore,
        Integer scale,
        String roundingMode,
        List<VariableDefinition> variables,
        List<GradeDefinition> grades
    ) {
    }

    private record VariableDefinition(
        String code,
        BigDecimal weight,
        MissingDefinition missing,
        List<BinDefinition> bins
    ) {
    }

    private record MissingDefinition(
        String action,
        String value,
        BigDecimal score,
        String reasonCode
    ) {
    }

    private record BinDefinition(
        String code,
        BigDecimal lower,
        BigDecimal upper,
        List<String> values,
        BigDecimal score,
        String reasonCode
    ) {
    }

    private record GradeDefinition(
        String grade,
        BigDecimal lower,
        BigDecimal upper
    ) {
    }
}
