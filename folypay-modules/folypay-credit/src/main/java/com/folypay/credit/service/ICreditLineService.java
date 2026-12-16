package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.domain.bo.CreditLineBo;
import com.folypay.credit.domain.vo.CreditLineVo;

import java.math.BigDecimal;

/**
 * 额度账户 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface ICreditLineService {

    /**
     * 根据额度账户ID查询
     */
    CreditLineVo selectLineById(Long lineId);

    /**
     * 根据授信合同ID查询额度账户
     */
    CreditLineVo selectLineByContractId(Long creditContractId);

    /**
     * 分页查询额度账户列表
     */
    PageResult<CreditLineVo> selectPageLineList(CreditLineBo bo, PageQuery pageQuery);

    /**
     * 占用额度(乐观锁 + 额度流水), 用于用信放款
     */
    void occupy(Long lineId, BigDecimal amount, String reason, String refType, String refNo);

    /**
     * 释放额度(乐观锁 + 额度流水), 用于还款恢复
     */
    void release(Long lineId, BigDecimal amount, String reason, String refType, String refNo);

    /**
     * 冻结额度
     */
    void freeze(Long lineId, String reason);

    /**
     * 解冻额度
     */
    void unfreeze(Long lineId, String reason);

    /** 将总额度调整到目标值并记录风险处置来源。 */
    void adjustTotal(Long lineId, BigDecimal targetTotal, String reason, String refType, String refNo);

}
