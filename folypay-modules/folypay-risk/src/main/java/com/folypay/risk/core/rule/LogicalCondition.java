package com.folypay.risk.core.rule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * ALL、ANY 或 NOT 逻辑条件。
 *
 * @param operator 逻辑组合符
 * @param children 子条件
 */
public record LogicalCondition(LogicalOperator operator, List<Condition> children) implements Condition {

    public LogicalCondition {
        if (operator == null) {
            throw new ConditionEvaluationException("逻辑操作符不能为空");
        }
        if (children == null || children.isEmpty()) {
            throw new ConditionEvaluationException(operator + " 至少需要一个子条件");
        }
        if (operator == LogicalOperator.NOT && children.size() != 1) {
            throw new ConditionEvaluationException("NOT 必须且只能包含一个子条件");
        }
        List<Condition> copy = new ArrayList<>(children.size());
        for (int index = 0; index < children.size(); index++) {
            Condition child = children.get(index);
            if (child == null) {
                throw new ConditionEvaluationException("子条件不能为 null，索引: " + index);
            }
            copy.add(child);
        }
        children = Collections.unmodifiableList(copy);
    }

    /**
     * 创建逻辑条件。
     *
     * @param operator 逻辑组合符
     * @param children 子条件
     * @return 逻辑条件
     */
    public static LogicalCondition of(LogicalOperator operator, Condition... children) {
        if (children == null) {
            throw new ConditionEvaluationException("子条件数组不能为 null");
        }
        return new LogicalCondition(operator, Arrays.asList(children));
    }
}
