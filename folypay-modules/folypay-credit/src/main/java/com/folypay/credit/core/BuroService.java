package com.folypay.credit.core;

/**
 * 征信查询服务(Buro de Credito)
 * 生产使用真实征信实现，本地模拟实现仅在非生产 Profile 加载
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface BuroService {

    /**
     * 按CURP查询征信评分
     *
     * @return 征信评分
     */
    Integer queryScore(String curp);

}
