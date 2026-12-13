package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.domain.bo.CreditContractBo;
import com.folypay.credit.domain.vo.CreditContractVo;

/**
 * 授信合同 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface ICreditContractService {

    /**
     * 分页查询授信合同列表
     */
    PageResult<CreditContractVo> selectPageContractList(CreditContractBo bo, PageQuery pageQuery);

    /**
     * 根据合同ID查询授信合同
     */
    CreditContractVo selectContractById(Long contractId);

    /**
     * 根据授信申请ID查询授信合同
     */
    CreditContractVo selectContractByApplyId(Long applyId);

}
