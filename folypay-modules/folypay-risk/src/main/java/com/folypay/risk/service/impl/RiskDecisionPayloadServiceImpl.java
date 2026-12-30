package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.domain.bo.RiskDecisionPayloadBo;
import com.folypay.risk.domain.vo.RiskDecisionPayloadVo;
import com.folypay.risk.mapper.RiskDecisionPayloadMapper;
import com.folypay.risk.service.IRiskDecisionPayloadService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 风险决策报文证据服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskDecisionPayloadServiceImpl extends ServiceImpl<RiskDecisionPayloadMapper, RiskDecisionPayload>
    implements IRiskDecisionPayloadService {

    private final RiskDecisionPayloadMapper payloadMapper;

    @Override
    public RiskDecisionPayloadVo queryById(Long payloadId) {
        return payloadMapper.selectVoById(payloadId);
    }

    @Override
    public PageResult<RiskDecisionPayloadVo> queryPageList(RiskDecisionPayloadBo bo, PageQuery pageQuery) {
        Page<RiskDecisionPayloadVo> result = payloadMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskDecisionPayloadVo> queryList(RiskDecisionPayloadBo bo) {
        return payloadMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskDecisionPayload> buildQueryWrapper(RiskDecisionPayloadBo bo) {
        return QueryBuilder.lambda(RiskDecisionPayload.class)
            .eqIfPresent(RiskDecisionPayload::getDecisionId, bo.getDecisionId())
            .eqIfText(RiskDecisionPayload::getPayloadType, bo.getPayloadType())
            .eqIfText(RiskDecisionPayload::getSensitiveLevel, bo.getSensitiveLevel())
            .orderByDesc(RiskDecisionPayload::getPayloadId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskDecisionPayloadBo bo) {
        RiskDecisionPayload add = MapstructUtils.convert(bo, RiskDecisionPayload.class);
        validEntityBeforeSave(add);
        boolean saved = payloadMapper.insert(add) > 0;
        if (saved) {
            bo.setPayloadId(add.getPayloadId());
        }
        return saved;
    }

    @Override
    public Boolean updateByBo(RiskDecisionPayloadBo bo) {
        throw new ServiceException("决策报文证据仅允许追加，不可修改");
    }

    private void validEntityBeforeSave(RiskDecisionPayload entity) {
        // 后续报文哈希、密级和留存策略校验在此扩展。
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("决策报文证据仅允许追加，不可删除");
    }
}
