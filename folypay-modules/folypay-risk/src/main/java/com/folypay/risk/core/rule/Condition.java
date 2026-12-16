package com.folypay.risk.core.rule;

/**
 * 可离线求值的结构化条件节点。
 */
public sealed interface Condition permits LogicalCondition, ComparisonCondition {
}
