package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.bo.RiskSampleBo;
import com.folypay.risk.domain.vo.RiskSampleVo;

import java.util.Collection;
import java.util.List;

/** 风险样本观察点、观察期和表现期服务。 */
public interface IRiskSampleService {
    /** 查询样本及标签历史。 */ RiskSampleVo queryById(Long sampleId);
    /** 分页查询样本。 */ PageResult<RiskSampleVo> queryPageList(RiskSampleBo bo, PageQuery pageQuery);
    /** 查询样本列表。 */ List<RiskSampleVo> queryList(RiskSampleBo bo);
    /** 按已发布Y定义登记样本并创建初始标签。 */ RiskSampleVo register(RiskSampleBo bo);
    /** 修改样本备注，观察期和拒绝口径不可直接改写。 */ Boolean updateByBo(RiskSampleBo bo);
    /** 使样本失效并追加失效标签版本。 */ RiskSampleVo invalidate(Long sampleId, String reason);
    /** 样本历史不允许删除。 */ Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
