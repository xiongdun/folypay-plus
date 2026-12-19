package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditInstallmentCommand;
import com.folypay.credit.domain.vo.CreditInstallmentCommandVo;

/** 分期客户幂等命令数据层。 */
public interface CreditInstallmentCommandMapper extends BaseMapperPlus<CreditInstallmentCommand, CreditInstallmentCommandVo> {
}
