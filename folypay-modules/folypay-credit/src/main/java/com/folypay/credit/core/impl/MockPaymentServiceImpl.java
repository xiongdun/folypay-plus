package com.folypay.credit.core.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.credit.core.PaymentService;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 支付通道本地模拟实现
 * 直接返回成功与模拟通道流水号, 接入真实支付通道时以新实现替换本 Bean
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Service
@Profile("!prod & !production")
@ConditionalOnProperty(prefix = "credit.payment.mock", name = "enabled", havingValue = "true")
public class MockPaymentServiceImpl implements PaymentService {

    /**
     * disburse
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String disburse(String clabe, BigDecimal amount, String billNo) {
        return "SIM-SPEI-" + IdWorker.getId();
    }

    /**
     * deduct
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String deduct(String clabe, BigDecimal amount, String applyNo) {
        return "SIM-PAY-" + IdWorker.getId();
    }

}
