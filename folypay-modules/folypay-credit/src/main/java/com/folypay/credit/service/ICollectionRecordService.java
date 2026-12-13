package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.domain.bo.CollectionRecordBo;
import com.folypay.credit.domain.vo.CollectionRecordVo;

import java.util.List;

/**
 * 催收记录 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface ICollectionRecordService {

    /**
     * 分页查询催收记录列表
     */
    PageResult<CollectionRecordVo> selectPageList(CollectionRecordBo bo, PageQuery pageQuery);

    /**
     * 新增催收记录
     */
    void insertRecord(CollectionRecordBo bo);

    /**
     * 根据借据ID查询催收时间线
     */
    List<CollectionRecordVo> selectByLoanContractId(Long loanContractId);

}
