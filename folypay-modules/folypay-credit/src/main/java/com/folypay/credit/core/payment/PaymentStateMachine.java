package com.folypay.credit.core.payment;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.enums.PaymentChannelResultEnum;
import com.folypay.credit.enums.PaymentStatusEnum;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 支付交易过程状态机。
 *
 * <p>渠道终态是单向的；未知只能通过原交易查单恢复，不能被映射为失败后重发。
 * 同一状态幂等，不把较旧的处理中通知覆盖到成功终态。</p>
 */
public final class PaymentStateMachine {

    private static final Map<PaymentStatusEnum, Set<PaymentStatusEnum>> TRANSITIONS =
        new EnumMap<>(PaymentStatusEnum.class);

    static {
        TRANSITIONS.put(PaymentStatusEnum.CREATED,
            EnumSet.of(PaymentStatusEnum.WAIT_PAY, PaymentStatusEnum.PROCESSING,
                PaymentStatusEnum.UNKNOWN, PaymentStatusEnum.SUCCESS,
                PaymentStatusEnum.FAILED, PaymentStatusEnum.EXPIRED));
        TRANSITIONS.put(PaymentStatusEnum.WAIT_PAY,
            EnumSet.of(PaymentStatusEnum.PROCESSING, PaymentStatusEnum.UNKNOWN,
                PaymentStatusEnum.SUCCESS, PaymentStatusEnum.FAILED, PaymentStatusEnum.EXPIRED));
        TRANSITIONS.put(PaymentStatusEnum.PROCESSING,
            EnumSet.of(PaymentStatusEnum.UNKNOWN, PaymentStatusEnum.RECOVERING,
                PaymentStatusEnum.SUCCESS, PaymentStatusEnum.FAILED, PaymentStatusEnum.EXPIRED));
        TRANSITIONS.put(PaymentStatusEnum.UNKNOWN,
            EnumSet.of(PaymentStatusEnum.WAIT_PAY, PaymentStatusEnum.PROCESSING,
                PaymentStatusEnum.RECOVERING, PaymentStatusEnum.SUCCESS,
                PaymentStatusEnum.FAILED, PaymentStatusEnum.EXPIRED));
        TRANSITIONS.put(PaymentStatusEnum.RECOVERING,
            EnumSet.of(PaymentStatusEnum.WAIT_PAY, PaymentStatusEnum.PROCESSING,
                PaymentStatusEnum.UNKNOWN, PaymentStatusEnum.SUCCESS,
                PaymentStatusEnum.FAILED, PaymentStatusEnum.EXPIRED));
        TRANSITIONS.put(PaymentStatusEnum.SUCCESS, EnumSet.noneOf(PaymentStatusEnum.class));
        TRANSITIONS.put(PaymentStatusEnum.FAILED, EnumSet.noneOf(PaymentStatusEnum.class));
        TRANSITIONS.put(PaymentStatusEnum.EXPIRED, EnumSet.noneOf(PaymentStatusEnum.class));
    }

    private PaymentStateMachine() {
    }

    public static boolean canTransition(String from, String to) {
        PaymentStatusEnum source = parse(from);
        PaymentStatusEnum target = parse(to);
        return source == target || TRANSITIONS.getOrDefault(source, Set.of()).contains(target);
    }

    public static void requireTransition(String from, String to) {
        if (!canTransition(from, to)) {
            throw new ServiceException("非法支付状态迁移:" + from + "->" + to);
        }
    }

    public static boolean terminal(String status) {
        return parse(status).terminal();
    }

    public static String channelResult(String status) {
        return switch (parse(status)) {
            case SUCCESS -> PaymentChannelResultEnum.SUCCESS.name();
            case FAILED -> PaymentChannelResultEnum.FAILED.name();
            case EXPIRED -> PaymentChannelResultEnum.EXPIRED.name();
            default -> PaymentChannelResultEnum.NONE.name();
        };
    }

    public static String finalFlag(String status) {
        return terminal(status) ? "Y" : "N";
    }

    /** 将适配器标准化状态规范为支付过程状态；未知值不得猜成成功。 */
    public static String normalizeProviderStatus(String status) {
        if (status == null) {
            return PaymentStatusEnum.UNKNOWN.getCode();
        }
        return switch (status.trim().toUpperCase()) {
            case "CREATED" -> PaymentStatusEnum.CREATED.getCode();
            case "WAIT_PAY", "PENDING", "PENDING_PAYMENT", "AWAITING_PAYMENT", "INSTRUCTED" ->
                PaymentStatusEnum.WAIT_PAY.getCode();
            case "PROCESSING", "IN_PROGRESS", "ACCEPTED" -> PaymentStatusEnum.PROCESSING.getCode();
            case "RECOVERING" -> PaymentStatusEnum.RECOVERING.getCode();
            case "SUCCESS", "PAID", "SETTLED", "COMPLETED" -> PaymentStatusEnum.SUCCESS.getCode();
            case "FAILED", "REJECTED", "CANCELLED", "CANCELED" -> PaymentStatusEnum.FAILED.getCode();
            case "EXPIRED", "TIMEOUT" -> PaymentStatusEnum.EXPIRED.getCode();
            default -> PaymentStatusEnum.UNKNOWN.getCode();
        };
    }

    private static PaymentStatusEnum parse(String status) {
        if (status == null) {
            throw new ServiceException("支付状态不能为空");
        }
        try {
            return PaymentStatusEnum.valueOf(status);
        } catch (IllegalArgumentException exception) {
            throw new ServiceException("未知支付状态:" + status);
        }
    }
}
