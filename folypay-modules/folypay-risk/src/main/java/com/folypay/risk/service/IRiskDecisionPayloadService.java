package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskDecisionPayloadBo;
import com.folypay.risk.domain.vo.RiskDecisionPayloadVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险决策报文证据服务。
 */
public interface IRiskDecisionPayloadService {

    /** 按报文证据ID查询 */
    RiskDecisionPayloadVo queryById(Long payloadId);

    /** 分页查询报文证据 */
    PageResult<RiskDecisionPayloadVo> queryPageList(RiskDecisionPayloadBo bo, PageQuery pageQuery);

    /** 查询报文证据列表 */
    List<RiskDecisionPayloadVo> queryList(RiskDecisionPayloadBo bo);

    /** 新增报文证据 */
    Boolean insertByBo(RiskDecisionPayloadBo bo);

    /** 修改报文证据 */
    Boolean updateByBo(RiskDecisionPayloadBo bo);

    /** 批量删除报文证据 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
