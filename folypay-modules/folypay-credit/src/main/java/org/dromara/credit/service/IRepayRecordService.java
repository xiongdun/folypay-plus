package org.dromara.credit.service;

import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.credit.domain.bo.RepayRecordBo;
import org.dromara.credit.domain.vo.RepayRecordVo;

import java.util.List;

/**
 * 还款流水 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface IRepayRecordService {

    /**
     * 分页查询还款流水列表
     */
    PageResult<RepayRecordVo> selectPageRecordList(RepayRecordBo bo, PageQuery pageQuery);

    /**
     * 根据借据ID查询还款流水
     */
    List<RepayRecordVo> selectByLoanContractId(Long loanContractId);

}
