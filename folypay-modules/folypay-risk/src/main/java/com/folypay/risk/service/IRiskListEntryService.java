package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskListEntryBo;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.enums.RiskListUnavailablePolicy;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 风险名单记录服务。
 */
public interface IRiskListEntryService {

    /** 按名单记录ID查询 */
    RiskListEntryVo queryById(Long entryId);

    /** 分页查询名单记录 */
    PageResult<RiskListEntryVo> queryPageList(RiskListEntryBo bo, PageQuery pageQuery);

    /** 查询名单记录列表 */
    List<RiskListEntryVo> queryList(RiskListEntryBo bo);

    /** 新增名单版本 */
    Boolean insertByBo(RiskListEntryBo bo);

    /** 修改当前版本；版本号变化时追加新记录并保留历史 */
    Boolean updateByBo(RiskListEntryBo bo);

    /** 名单历史不允许删除，应通过停用或失效时间管理 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);

    /** 查询对象在决策时点的有效记录 */
    List<RiskListEntryVo> queryEffective(String subjectType, String subjectHash, LocalDateTime decisionTime);

    /** 按显式不可用策略执行名单命中查询 */
    RiskListMatchResultVo matchEffective(String subjectType, String subjectHash, LocalDateTime decisionTime,
                                         RiskListUnavailablePolicy unavailablePolicy);
}
