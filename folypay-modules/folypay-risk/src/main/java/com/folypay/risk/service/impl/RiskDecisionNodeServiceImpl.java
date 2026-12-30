package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.bo.RiskDecisionNodeBo;
import com.folypay.risk.domain.vo.RiskDecisionNodeVo;
import com.folypay.risk.mapper.RiskDecisionNodeMapper;
import com.folypay.risk.service.IRiskDecisionNodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 风险决策节点证据服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskDecisionNodeServiceImpl extends ServiceImpl<RiskDecisionNodeMapper, RiskDecisionNode>
    implements IRiskDecisionNodeService {

    private final RiskDecisionNodeMapper decisionNodeMapper;

    @Override
    public RiskDecisionNodeVo queryById(Long nodeRecordId) {
        return decisionNodeMapper.selectVoById(nodeRecordId);
    }

    @Override
    public PageResult<RiskDecisionNodeVo> queryPageList(RiskDecisionNodeBo bo, PageQuery pageQuery) {
        Page<RiskDecisionNodeVo> result = decisionNodeMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskDecisionNodeVo> queryList(RiskDecisionNodeBo bo) {
        return decisionNodeMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskDecisionNode> buildQueryWrapper(RiskDecisionNodeBo bo) {
        return QueryBuilder.lambda(RiskDecisionNode.class)
            .eqIfPresent(RiskDecisionNode::getDecisionId, bo.getDecisionId())
            .eqIfPresent(RiskDecisionNode::getAttemptNo, bo.getAttemptNo())
            .eqIfText(RiskDecisionNode::getNodeId, bo.getNodeId())
            .eqIfText(RiskDecisionNode::getNodeStatus, bo.getNodeStatus())
            .orderByDesc(RiskDecisionNode::getNodeRecordId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskDecisionNodeBo bo) {
        RiskDecisionNode add = MapstructUtils.convert(bo, RiskDecisionNode.class);
        validEntityBeforeSave(add);
        boolean saved = decisionNodeMapper.insert(add) > 0;
        if (saved) {
            bo.setNodeRecordId(add.getNodeRecordId());
        }
        return saved;
    }

    @Override
    public Boolean updateByBo(RiskDecisionNodeBo bo) {
        throw new ServiceException("决策节点证据仅允许追加，不可修改");
    }

    private void validEntityBeforeSave(RiskDecisionNode entity) {
        // 后续节点追加写约束在此扩展。
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("决策节点证据仅允许追加，不可删除");
    }
}
