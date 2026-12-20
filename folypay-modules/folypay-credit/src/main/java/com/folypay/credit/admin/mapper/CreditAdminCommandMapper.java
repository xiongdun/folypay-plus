package com.folypay.credit.admin.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.admin.domain.CreditAdminCommand;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;

/**
 * 信贷管理命令幂等回执 Mapper。
 */
public interface CreditAdminCommandMapper extends BaseMapperPlus<CreditAdminCommand, CreditCommandReceiptVo> {
}
