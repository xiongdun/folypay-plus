package com.folypay.mall.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Set;

/**
 * 正式资料提交状态
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Getter
@AllArgsConstructor
public enum InstallmentSubmissionStatusEnum {
    PENDING("本地已登记,等待credit受理"),
    ACCEPTED("credit已受理"),
    PROCESSING("credit处理中"),
    REJECTED("资料校验或业务规则拒绝"),
    UNKNOWN("调用结果未知,必须按原请求号恢复");

    private static final Set<String> READ_ONLY_STATUSES = Set.of(
        PENDING.name(), ACCEPTED.name(), PROCESSING.name(), UNKNOWN.name());

    private final String label;

    /**
     * 判断该状态是否禁止继续普通编辑草稿。
     */
    public static boolean isReadOnly(String status) {
        return status != null && READ_ONLY_STATUSES.contains(status);
    }
}
