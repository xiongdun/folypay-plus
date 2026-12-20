package com.folypay.credit.core.impl;

import com.folypay.credit.core.BuroService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 征信查询本地模拟实现
 * 返回固定评分, 接入真实 Buro de Credito 时以新实现替换本 Bean
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Service
@Profile("!prod & !production")
public class MockBuroServiceImpl implements BuroService {

    /**
     * query score
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Integer queryScore(String curp) {
        return 650;
    }

}
