package org.dromara.credit.core.impl;

import org.dromara.credit.core.BuroService;
import org.springframework.stereotype.Service;

/**
 * 征信查询本地模拟实现
 * 返回固定评分, 接入真实 Buro de Credito 时以新实现替换本 Bean
 *
 * @author folypay
 */
@Service
public class MockBuroServiceImpl implements BuroService {

    @Override
    public Integer queryScore(String curp) {
        return 650;
    }

}
