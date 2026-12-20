package com.folypay.credit.service;

import com.folypay.credit.api.domain.apply.RemoteApplyMessage;

import java.math.BigDecimal;

/**
 * 进件受理扩展 服务层(联系人/担保人/收入与负债/授权/验证结果)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface ICreditIntakeExtraService {

    /**
     * 保存在进件报文的扩展分区: 授权、联系人、担保人、收入与负债
     *
     * @param message    进件报文
     * @param applyId    授信申请ID
     * @param customerId 借款人客户ID
     */
    void saveExtras(RemoteApplyMessage message, Long applyId, Long customerId);

    /** 在同一事务内逻辑删除并重建原申请的扩展资料分区。 */
    void replaceExtras(RemoteApplyMessage message, Long applyId, Long customerId);

    /**
     * 计算某申请的负债收入比: 月度负债月供合计 / 收入合计
     *
     * @param applyId 授信申请ID
     * @return 比例(0~1的小数), 无收入时返回null
     */
    BigDecimal calculateDebtToIncomeRatio(Long applyId);

    /**
     * 保存一条验证结果
     *
     * @param applyId      授信申请ID
     * @param checkType    验证类型
     * @param result       结果
     * @param score        分数
     * @param source       来源
     * @param rawResponse  原始响应
     */
    void saveVerification(Long applyId, String checkType, String result, BigDecimal score, String source, String rawResponse);

}
