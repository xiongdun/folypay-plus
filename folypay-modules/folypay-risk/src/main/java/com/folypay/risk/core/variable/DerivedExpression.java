package com.folypay.risk.core.variable;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 受约束的派生计算函数树，只支持白名单函数与四则运算，不解析 SQL、脚本或任意表达式。
 */
public sealed interface DerivedExpression {

    /** 当前函数树引擎版本。 */
    String ENGINE_VERSION = "FUNC-1";

    /** 受控函数白名单。 */
    Set<String> ALLOWED_FUNCTIONS = Set.of(
        "DATEDIFF", "FORMAT_DATE", "STRING_LENGTH", "STRING_CONCAT", "STRING_LOWER", "STRING_UPPER",
        "REGEX_MATCH", "SET_CONTAINS", "SET_DISTINCT_COUNT", "COUNT", "WINDOW_COUNT", "WINDOW_SUM",
        "WINDOW_AVG", "WINDOW_MIN", "WINDOW_MAX", "RATIO", "TIME_DECAY", "COALESCE", "CAP", "ROUND",
        "IF", "ABS");

    /** 计算表达式值；依赖缺失时 Reference 返回 null，由函数或根解析按批准路径处理。 */
    Object evaluate(Map<String, ResolvedVariable> dependencies);

    /** 函数名规范化并校验白名单。 */
    static String canonicalFunction(String name, String position) {
        if (name == null || name.isBlank()) {
            throw new VariableResolutionException("派生表达式函数名不能为空位置: " + position);
        }
        String normalized = name.trim().toUpperCase().replace('-', '_');
        normalized = switch (normalized) {
            case "DATE_DIFF" -> "DATEDIFF";
            case "DATE_FORMAT" -> "FORMAT_DATE";
            case "LENGTH" -> "STRING_LENGTH";
            case "CONCAT" -> "STRING_CONCAT";
            case "LOWER" -> "STRING_LOWER";
            case "UPPER" -> "STRING_UPPER";
            case "MATCHES" -> "REGEX_MATCH";
            case "CONTAINS" -> "SET_CONTAINS";
            case "DISTINCT_COUNT" -> "SET_DISTINCT_COUNT";
            case "NULL_DEFAULT", "DEFAULT" -> "COALESCE";
            case "CONDITION" -> "IF";
            default -> normalized;
        };
        if (!ALLOWED_FUNCTIONS.contains(normalized)) {
            throw new VariableResolutionException("派生表达式非法函数: " + name + " 位置: " + position);
        }
        return normalized;
    }

    record Constant(BigDecimal value) implements DerivedExpression {
        public Constant {
            if (value == null) {
                throw new IllegalArgumentException("派生常量不能为空");
            }
        }

        @Override
        public Object evaluate(Map<String, ResolvedVariable> dependencies) {
            return value;
        }
    }

    record Text(String value) implements DerivedExpression {
        public Text {
            if (value == null) {
                throw new IllegalArgumentException("派生文本常量不能为空");
            }
        }

        @Override
        public Object evaluate(Map<String, ResolvedVariable> dependencies) {
            return value;
        }
    }

    record BooleanValue(boolean value) implements DerivedExpression {
        @Override
        public Object evaluate(Map<String, ResolvedVariable> dependencies) {
            return value;
        }
    }

    record ListExpression(List<DerivedExpression> items) implements DerivedExpression {
        public ListExpression {
            items = items == null ? List.of() : List.copyOf(items);
        }

        @Override
        public Object evaluate(Map<String, ResolvedVariable> dependencies) {
            List<Object> values = new ArrayList<>(items.size());
            for (DerivedExpression item : items) {
                values.add(item.evaluate(dependencies));
            }
            return values;
        }
    }

    record Reference(String variableCode) implements DerivedExpression {
        public Reference {
            if (variableCode == null || variableCode.isBlank()) {
                throw new IllegalArgumentException("派生引用变量不能为空");
            }
        }

        @Override
        public Object evaluate(Map<String, ResolvedVariable> dependencies) {
            ResolvedVariable variable = dependencies.get(variableCode);
            if (variable == null) {
                throw new VariableResolutionException("派生依赖尚未解析: " + variableCode);
            }
            return variable.missing() ? null : variable.value();
        }
    }

    record Binary(Operator operator, DerivedExpression left, DerivedExpression right) implements DerivedExpression {
        public Binary {
            if (operator == null || left == null || right == null) {
                throw new IllegalArgumentException("二元派生表达式不完整");
            }
        }

        @Override
        public Object evaluate(Map<String, ResolvedVariable> dependencies) {
            BigDecimal leftValue = numbers(left.evaluate(dependencies), "二元运算左操作数");
            BigDecimal rightValue = numbers(right.evaluate(dependencies), "二元运算右操作数");
            if (leftValue == null || rightValue == null) {
                return null;
            }
            return switch (operator) {
                case ADD -> leftValue.add(rightValue, MathContext.DECIMAL128);
                case SUBTRACT -> leftValue.subtract(rightValue, MathContext.DECIMAL128);
                case MULTIPLY -> leftValue.multiply(rightValue, MathContext.DECIMAL128);
                case DIVIDE -> {
                    if (rightValue.signum() == 0) {
                        throw new VariableResolutionException("派生表达式除数不能为0");
                    }
                    yield leftValue.divide(rightValue, MathContext.DECIMAL128);
                }
            };
        }
    }

    record Function(String name, List<DerivedExpression> arguments, Map<String, Object> options)
        implements DerivedExpression {
        public Function {
            name = canonicalFunction(name, "$");
            arguments = arguments == null ? List.of() : List.copyOf(arguments);
            options = options == null ? Map.of() : Map.copyOf(options);
        }

        public Function(String name, List<DerivedExpression> arguments) {
            this(name, arguments, Map.of());
        }

        @Override
        public Object evaluate(Map<String, ResolvedVariable> dependencies) {
            return switch (name) {
                case "IF" -> evaluateIf(dependencies);
                case "COALESCE" -> evaluateCoalesce(dependencies);
                default -> evaluateStandard(dependencies);
            };
        }

        private Object evaluateIf(Map<String, ResolvedVariable> dependencies) {
            if (arguments.size() < 2 || arguments.size() > 3) {
                throw new VariableResolutionException("IF函数需要2或3个参数");
            }
            boolean condition = truthy(arguments.get(0).evaluate(dependencies));
            if (condition) {
                return arguments.get(1).evaluate(dependencies);
            }
            return arguments.size() == 3 ? arguments.get(2).evaluate(dependencies) : null;
        }

        private Object evaluateCoalesce(Map<String, ResolvedVariable> dependencies) {
            for (DerivedExpression argument : arguments) {
                Object value = argument.evaluate(dependencies);
                if (value != null) {
                    return value;
                }
            }
            return null;
        }

        private Object evaluateStandard(Map<String, ResolvedVariable> dependencies) {
            List<Object> values = new ArrayList<>(arguments.size());
            for (DerivedExpression argument : arguments) {
                values.add(argument.evaluate(dependencies));
            }
            return switch (name) {
                case "DATEDIFF" -> dateDiff(values);
                case "FORMAT_DATE" -> formatDate(values);
                case "STRING_LENGTH" -> text(values, 0) == null ? null
                    : BigDecimal.valueOf(text(values, 0).length());
                case "STRING_CONCAT" -> concat(values);
                case "STRING_LOWER" -> text(values, 0) == null ? null : text(values, 0).toLowerCase();
                case "STRING_UPPER" -> text(values, 0) == null ? null : text(values, 0).toUpperCase();
                case "REGEX_MATCH" -> regexMatch(values);
                case "SET_CONTAINS" -> setContains(values);
                case "SET_DISTINCT_COUNT" -> distinctCount(values);
                case "COUNT" -> BigDecimal.valueOf(flatten(values).stream().filter(Objects::nonNull).count());
                case "WINDOW_COUNT" -> windowCount(values);
                case "WINDOW_SUM" -> windowAggregate(values, "SUM");
                case "WINDOW_AVG" -> windowAggregate(values, "AVG");
                case "WINDOW_MIN" -> windowAggregate(values, "MIN");
                case "WINDOW_MAX" -> windowAggregate(values, "MAX");
                case "RATIO" -> ratio(values);
                case "TIME_DECAY" -> timeDecay(values);
                case "CAP" -> cap(values);
                case "ROUND" -> round(values);
                case "ABS" -> abs(values, 0);
                default -> throw new VariableResolutionException("派生表达式非法函数: " + name);
            };
        }

        private Object dateDiff(List<Object> values) {
            requireCount(values, 2, "DATEDIFF");
            Instant left = instant(values.get(0));
            Instant right = instant(values.get(1));
            if (left == null || right == null) {
                return null;
            }
            String unit = options.getOrDefault("unit", "DAY").toString().toUpperCase();
            long result = switch (unit) {
                case "DAY" -> ChronoUnit.DAYS.between(right, left);
                case "HOUR" -> ChronoUnit.HOURS.between(right, left);
                case "MINUTE" -> ChronoUnit.MINUTES.between(right, left);
                default -> throw new VariableResolutionException("DATEDIFF不支持的单位: " + unit);
            };
            return BigDecimal.valueOf(result);
        }

        private Object formatDate(List<Object> values) {
            requireCount(values, 2, "FORMAT_DATE");
            Instant instant = instant(values.get(0));
            String pattern = text(values, 1);
            if (instant == null || pattern == null) {
                return null;
            }
            try {
                return DateTimeFormatter.ofPattern(pattern).format(LocalDateTime.ofInstant(instant, ZoneOffset.UTC));
            } catch (IllegalArgumentException exception) {
                throw new VariableResolutionException("日期格式非法: " + pattern, exception);
            }
        }

        private Object concat(List<Object> values) {
            StringBuilder builder = new StringBuilder();
            for (Object value : values) {
                if (value != null) {
                    builder.append(value);
                }
            }
            return builder.toString();
        }

        private Object regexMatch(List<Object> values) {
            requireCount(values, 2, "REGEX_MATCH");
            String input = text(values, 0);
            String regex = text(values, 1);
            if (input == null || regex == null) {
                return BigDecimal.ZERO;
            }
            try {
                return Pattern.compile(regex).matcher(input).find() ? BigDecimal.ONE : BigDecimal.ZERO;
            } catch (PatternSyntaxException exception) {
                throw new VariableResolutionException("正则表达式非法: " + regex, exception);
            }
        }

        private Object setContains(List<Object> values) {
            requireCount(values, 2, "SET_CONTAINS");
            Object container = values.get(0);
            Object target = values.get(1);
            if (container == null || target == null) {
                return BigDecimal.ZERO;
            }
            boolean contains;
            if (container instanceof Collection<?> collection) {
                contains = collection.stream().anyMatch(item -> valueEquals(item, target));
            } else if (container instanceof Map<?, ?> map) {
                contains = map.containsKey(target) || map.values().stream().anyMatch(item -> valueEquals(item, target));
            } else {
                contains = valueEquals(container, target);
            }
            return contains ? BigDecimal.ONE : BigDecimal.ZERO;
        }

        private Object distinctCount(List<Object> values) {
            Set<String> distinct = new LinkedHashSet<>();
            for (Object value : flatten(values)) {
                if (value != null) {
                    distinct.add(canonicalKey(value));
                }
            }
            return BigDecimal.valueOf(distinct.size());
        }

        private Object windowCount(List<Object> values) {
            return BigDecimal.valueOf(flatten(values).stream().filter(Objects::nonNull).count());
        }

        private Object windowAggregate(List<Object> values, String operation) {
            List<BigDecimal> numbers = new ArrayList<>();
            for (Object value : flatten(values)) {
                if (value != null) {
                    numbers.add(numbers(value, name));
                }
            }
            if (numbers.isEmpty()) {
                return "SUM".equals(operation) ? BigDecimal.ZERO : null;
            }
            BigDecimal sum = BigDecimal.ZERO;
            BigDecimal min = numbers.getFirst();
            BigDecimal max = numbers.getFirst();
            for (BigDecimal number : numbers) {
                sum = sum.add(number, MathContext.DECIMAL128);
                min = min.min(number);
                max = max.max(number);
            }
            return switch (operation) {
                case "SUM" -> sum;
                case "AVG" -> sum.divide(BigDecimal.valueOf(numbers.size()), MathContext.DECIMAL128);
                case "MIN" -> min;
                case "MAX" -> max;
                default -> throw new VariableResolutionException("窗口函数不支持: " + operation);
            };
        }

        private Object ratio(List<Object> values) {
            requireCount(values, 2, "RATIO");
            BigDecimal numerator = numbers(values.get(0), "RATIO");
            BigDecimal denominator = numbers(values.get(1), "RATIO");
            if (numerator == null || denominator == null) {
                return null;
            }
            if (denominator.signum() == 0) {
                throw new VariableResolutionException("比率分母不能为0");
            }
            int scale = integerOption("scale", 6);
            return numerator.divide(denominator, scale, RoundingMode.HALF_UP);
        }

        private Object timeDecay(List<Object> values) {
            requireCount(values, 3, "TIME_DECAY");
            Instant eventTime = instant(values.get(0));
            Instant referenceTime = instant(values.get(1));
            BigDecimal halfLifeDays = numbers(values.get(2), "TIME_DECAY");
            if (eventTime == null || referenceTime == null || halfLifeDays == null) {
                return null;
            }
            if (halfLifeDays.signum() <= 0) {
                throw new VariableResolutionException("时间衰减半衰期必须大于0");
            }
            double elapsedDays = Duration.between(eventTime, referenceTime).toMillis() / 86_400_000.0D;
            double decayed = Math.exp(-Math.log(2.0D) * elapsedDays / halfLifeDays.doubleValue());
            return BigDecimal.valueOf(decayed).setScale(integerOption("scale", 8), RoundingMode.HALF_UP);
        }

        private Object cap(List<Object> values) {
            if (values.isEmpty() || values.size() > 3) {
                throw new VariableResolutionException("CAP函数需要1至3个参数");
            }
            BigDecimal value = numbers(values.get(0), "CAP");
            if (value == null) {
                return null;
            }
            BigDecimal lower = null;
            BigDecimal upper = null;
            if (values.size() == 2) {
                upper = numbers(values.get(1), "CAP");
            } else if (values.size() == 3) {
                lower = numbers(values.get(1), "CAP");
                upper = numbers(values.get(2), "CAP");
            }
            if (lower != null) {
                value = value.max(lower);
            }
            if (upper != null) {
                value = value.min(upper);
            }
            return value;
        }

        private Object round(List<Object> values) {
            if (values.isEmpty() || values.size() > 2) {
                throw new VariableResolutionException("ROUND函数需要1或2个参数");
            }
            BigDecimal value = numbers(values.get(0), "ROUND");
            if (value == null) {
                return null;
            }
            int scale = values.size() == 2 && values.get(1) != null
                ? numbers(values.get(1), "ROUND").intValue() : integerOption("scale", 2);
            if (scale < 0 || scale > 12) {
                throw new VariableResolutionException("ROUND精度必须在0到12之间");
            }
            return value.setScale(scale, RoundingMode.HALF_UP);
        }

        private Object abs(List<Object> values, int index) {
            BigDecimal value = numbers(values.get(index), "ABS");
            return value == null ? null : value.abs();
        }

        private void requireCount(List<Object> values, int expected, String function) {
            if (values.size() != expected) {
                throw new VariableResolutionException(function + "函数参数数量不匹配，期望" + expected
                    + "实际" + values.size());
            }
        }

        private int integerOption(String key, int fallback) {
            Object value = options.get(key);
            if (value == null) {
                return fallback;
            }
            BigDecimal decimal = numbers(value, key);
            return decimal.intValueExact();
        }
    }

    enum Operator {
        ADD,
        SUBTRACT,
        MULTIPLY,
        DIVIDE
    }

    private static Object flatten(Object value) {
        if (value instanceof List<?> list) {
            return list;
        }
        return List.of(value);
    }

    private static List<Object> flatten(List<Object> values) {
        if (values.size() == 1 && values.getFirst() instanceof Collection<?> collection) {
            return new ArrayList<>(collection);
        }
        List<Object> flattened = new ArrayList<>();
        for (Object value : values) {
            if (value instanceof Collection<?> collection) {
                flattened.addAll(collection);
            } else {
                flattened.add(value);
            }
        }
        return flattened;
    }

    private static BigDecimal numbers(Object value, String context) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Boolean bool) {
            return bool ? BigDecimal.ONE : BigDecimal.ZERO;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return new BigDecimal(text.trim());
            } catch (NumberFormatException ignored) {
                throw new VariableResolutionException(context + "不是数值: " + text);
            }
        }
        throw new VariableResolutionException(context + "不是数值: " + value.getClass().getSimpleName());
    }

    private static String text(List<Object> values, int index) {
        if (index >= values.size() || values.get(index) == null) {
            return null;
        }
        Object value = values.get(index);
        if (value instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        return value.toString();
    }

    private static Instant instant(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Instant instant) {
            return instant;
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.toInstant(ZoneOffset.UTC);
        }
        if (value instanceof LocalDate date) {
            return date.atStartOfDay().toInstant(ZoneOffset.UTC);
        }
        if (value instanceof Number number) {
            return Instant.ofEpochMilli(number.longValue());
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return LocalDateTime.parse(text.trim()).toInstant(ZoneOffset.UTC);
            } catch (RuntimeException ignored) {
                try {
                    return Instant.parse(text.trim());
                } catch (RuntimeException ignoredAgain) {
                    try {
                        return LocalDate.parse(text.trim()).atStartOfDay().toInstant(ZoneOffset.UTC);
                    } catch (RuntimeException invalid) {
                        throw new VariableResolutionException("不是合法时间: " + text);
                    }
                }
            }
        }
        throw new VariableResolutionException("不是合法时间: " + value.getClass().getSimpleName());
    }

    private static boolean truthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.signum() != 0;
        }
        if (value instanceof Number number) {
            return number.doubleValue() != 0D;
        }
        return !value.toString().isBlank() && !"false".equalsIgnoreCase(value.toString());
    }

    private static boolean valueEquals(Object left, Object right) {
        if (left == null || right == null) {
            return left == right;
        }
        if (left instanceof Number && right instanceof Number) {
            return numbers(left, "集合比较").compareTo(numbers(right, "集合比较")) == 0;
        }
        if (left instanceof Number || right instanceof Number) {
            try {
                return numbers(left, "集合比较").compareTo(numbers(right, "集合比较")) == 0;
            } catch (RuntimeException ignored) {
                // 数值与非数值字符串不相等
            }
        }
        return Objects.equals(left.toString(), right.toString());
    }

    private static String canonicalKey(Object value) {
        if (value instanceof Number) {
            return numbers(value, "去重").stripTrailingZeros().toPlainString();
        }
        return value.toString();
    }
}
