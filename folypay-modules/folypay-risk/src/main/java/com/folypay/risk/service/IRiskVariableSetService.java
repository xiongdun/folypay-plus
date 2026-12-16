package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskVariableSetBo;
import com.folypay.risk.domain.vo.RiskVariableSetVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险变量集版本服务。
 */
public interface IRiskVariableSetService {

    /** 按变量集ID查询 */
    RiskVariableSetVo queryById(Long variableSetId);

    /** 分页查询变量集版本 */
    PageResult<RiskVariableSetVo> queryPageList(RiskVariableSetBo bo, PageQuery pageQuery);

    /** 查询变量集版本列表 */
    List<RiskVariableSetVo> queryList(RiskVariableSetBo bo);

    /** 新建变量集草稿版本 */
    Boolean insertByBo(RiskVariableSetBo bo);

    /** 修改变量集草稿 */
    Boolean updateByBo(RiskVariableSetBo bo);

    /** 发布并冻结变量版本清单、制品哈希及变量集血缘 */
    RiskVariableSetVo publish(Long variableSetId);

    /** 已发布变量集不可删除 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
