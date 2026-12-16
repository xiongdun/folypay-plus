package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskSampleLabelBo;
import com.folypay.risk.domain.vo.RiskSampleLabelVo;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** 风险样本标签追加、成熟和失效服务。 */
public interface IRiskSampleLabelService {
    /** 查询标签详情。 */ RiskSampleLabelVo queryById(Long labelId);
    /** 分页查询标签。 */ PageResult<RiskSampleLabelVo> queryPageList(RiskSampleLabelBo bo, PageQuery pageQuery);
    /** 查询标签列表。 */ List<RiskSampleLabelVo> queryList(RiskSampleLabelBo bo);
    /** 查询样本标签版本历史。 */ List<RiskSampleLabelVo> queryBySampleId(Long sampleId);
    /** 为已登记样本创建未成熟或不适用初始标签。 */ RiskSampleLabelVo initialize(RiskSample sample, RiskYDef yDef);
    /** 追加标签修正；拒绝样本只允许独立拒绝推断口径。 */ RiskSampleLabelVo append(RiskSampleLabelBo bo);
    /** 成熟所有表现期已结束的标签，返回处理数量。 */ int matureDue(LocalDateTime now);
    /** 为样本的每个Y定义追加失效标签版本。 */ int invalidateForSample(Long sampleId, String reason);
    /** 历史标签不可修改。 */ Boolean updateByBo(RiskSampleLabelBo bo);
    /** 历史标签不可删除。 */ Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
