package org.dromara.credit.core;

/**
 * 征信查询服务(Buro de Credito)
 * 本地模拟实现, 预留真实征信对接扩展点
 *
 * @author folypay
 */
public interface BuroService {

    /**
     * 按CURP查询征信评分
     *
     * @return 征信评分(模拟)
     */
    Integer queryScore(String curp);

}
