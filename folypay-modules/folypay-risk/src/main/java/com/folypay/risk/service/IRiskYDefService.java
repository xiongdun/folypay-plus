package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskYDefBo;
import com.folypay.risk.domain.vo.RiskYDefVo;

import java.util.Collection;
import java.util.List;

/** 风险Y定义版本服务。 */
public interface IRiskYDefService {
    /** 查询Y定义。 */ RiskYDefVo queryById(Long yDefId);
    /** 分页查询Y定义。 */ PageResult<RiskYDefVo> queryPageList(RiskYDefBo bo, PageQuery pageQuery);
    /** 查询Y定义列表。 */ List<RiskYDefVo> queryList(RiskYDefBo bo);
    /** 登记Y定义草稿。 */ RiskYDefVo insertByBo(RiskYDefBo bo);
    /** 修改Y定义草稿。 */ Boolean updateByBo(RiskYDefBo bo);
    /** 发布并冻结Y定义。 */ RiskYDefVo publish(Long yDefId);
    /** 已被引用的Y定义不允许删除。 */ Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
