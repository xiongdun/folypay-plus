package org.dromara.credit.service;

import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.credit.domain.bo.LoanContractBo;
import org.dromara.credit.domain.vo.LoanContractVo;

import java.util.List;

/**
 * 用信合同(借据) 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface ILoanContractService {

    /**
     * 分页查询用信合同列表
     */
    PageResult<LoanContractVo> selectPageContractList(LoanContractBo bo, PageQuery pageQuery);

    /**
     * 根据借据ID查询用信合同
     */
    LoanContractVo selectContractById(Long loanContractId);

    /**
     * 根据借据编号查询用信合同
     */
    LoanContractVo selectContractByBillNo(String billNo);

    /**
     * 根据授信合同ID查询全部借据
     */
    List<LoanContractVo> selectByCreditContractId(Long creditContractId);

}
