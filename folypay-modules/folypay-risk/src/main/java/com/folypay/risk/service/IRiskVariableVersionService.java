package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskVariableVersionBo;
import com.folypay.risk.domain.vo.RiskVariableVersionVo;

import java.util.Collection;
import java.util.List;

/**
 * 风险变量版本服务。
 */
public interface IRiskVariableVersionService {

    /** 按变量版本ID查询 */
    RiskVariableVersionVo queryById(Long variableVersionId);

    /** 分页查询变量版本 */
    PageResult<RiskVariableVersionVo> queryPageList(RiskVariableVersionBo bo, PageQuery pageQuery);

    /** 查询变量版本列表 */
    List<RiskVariableVersionVo> queryList(RiskVariableVersionBo bo);

    /** 查询变量的全部历史版本 */
    List<RiskVariableVersionVo> queryByVariableId(Long variableId);

    /** 创建新计算口径版本，重复同口径请求幂等返回已有版本 */
    RiskVariableVersionVo createNewVersion(RiskVariableVersionBo bo);

    /** 创建新计算口径版本 */
    Boolean insertByBo(RiskVariableVersionBo bo);

    /** 修改草稿的非口径信息；口径变化必须创建新版本 */
    Boolean updateByBo(RiskVariableVersionBo bo);

    /** 循环检测通过后发布变量版本并更新当前版本指针 */
    RiskVariableVersionVo publish(Long variableVersionId);

    /** 退役已发布变量版本并立即阻断后续决策引用 */
    RiskVariableVersionVo retire(Long variableVersionId, String reason);

    /** 禁止删除历史版本 */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
