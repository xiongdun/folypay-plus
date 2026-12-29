package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallPromotion;
import com.folypay.mall.domain.MallPromotionGoods;
import com.folypay.mall.domain.bo.MallPromotionBo;
import com.folypay.mall.domain.vo.MallPromotionVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallPromotionGoodsMapper;
import com.folypay.mall.mapper.MallPromotionMapper;
import com.folypay.mall.service.IMallPromotionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 促销活动Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class MallPromotionServiceImpl implements IMallPromotionService {

    private final MallPromotionMapper promotionMapper;
    private final MallPromotionGoodsMapper promotionGoodsMapper;

    /**
     * 查询促销活动
     *
     * @param promotionId 主键
     * @return 促销活动
     */
    @Override
    public MallPromotionVo queryById(Long promotionId) {
        MallPromotionVo vo = promotionMapper.selectVoById(promotionId);
        if (vo != null) {
            vo.setGoodsIds(queryGoodsIds(promotionId));
        }
        return vo;
    }

    /**
     * 分页查询促销活动列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 促销活动分页列表
     */
    @Override
    public PageResult<MallPromotionVo> queryPageList(MallPromotionBo bo, PageQuery pageQuery) {
        Page<MallPromotionVo> result = promotionMapper.selectVoPage(pageQuery.build(), buildAdminQueryWrapper(bo));
        fillGoodsIds(result.getRecords());
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    /**
     * 查询当前进行中且已启用的促销活动
     *
     * @return 进行中的促销活动列表
     */
    @Override
    public List<MallPromotionVo> queryOngoingList() {
        LocalDateTime now = MallTime.now();
        MallPromotionBo bo = new MallPromotionBo();
        bo.setStatus(EnableStatusEnum.ENABLE.getCode());
        List<MallPromotionVo> ongoing = promotionMapper.selectVoList(buildQueryWrapper(bo)).stream()
            .filter(vo -> isOngoing(vo.getStatus(), vo.getStartTime(), vo.getEndTime(), now))
            .toList();
        fillGoodsIds(ongoing);
        return ongoing;
    }

    private LambdaQueryWrapper<MallPromotion> buildQueryWrapper(MallPromotionBo bo) {
        return QueryBuilder.lambda(MallPromotion.class)
            .likeIfText(MallPromotion::getTitleEs, bo.getTitleEs())
            .eqIfText(MallPromotion::getStatus, bo.getStatus())
            .orderByAsc(MallPromotion::getSortOrder)
            .orderByDesc(MallPromotion::getPromotionId)
            .build();
    }

    private LambdaQueryWrapper<MallPromotion> buildAdminQueryWrapper(MallPromotionBo bo) {
        return QueryBuilder.lambda(MallPromotion.class)
            .likeIfText(MallPromotion::getTitleEs, bo.getTitleEs())
            .eqIfText(MallPromotion::getStatus, bo.getStatus())
            .orderByDesc(MallPromotion::getPromotionId)
            .build();
    }

    /**
     * 新增促销活动并保存关联商品
     *
     * @param bo 促销活动
     * @return 是否新增成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean insertByBo(MallPromotionBo bo) {
        // 校验在前,保证数据不合法时不写入任何数据
        validPromotion(bo);
        MallPromotion add = MapstructUtils.convert(bo, MallPromotion.class);
        if (StringUtils.isBlank(add.getStatus())) {
            add.setStatus(EnableStatusEnum.ENABLE.getCode());
        }
        if (add.getSortOrder() == null) {
            add.setSortOrder(0);
        }
        boolean flag = promotionMapper.insert(add) > 0;
        if (flag) {
            bo.setPromotionId(add.getPromotionId());
            saveRelations(add.getPromotionId(), bo.getGoodsIds());
        }
        return flag;
    }

    /**
     * 修改促销活动并替换关联商品
     *
     * @param bo 促销活动
     * @return 是否修改成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateByBo(MallPromotionBo bo) {
        validPromotion(bo);
        MallPromotion update = MapstructUtils.convert(bo, MallPromotion.class);
        boolean flag = promotionMapper.updateById(update) > 0;
        if (flag) {
            saveRelations(bo.getPromotionId(), bo.getGoodsIds());
        }
        return flag;
    }

    /**
     * 校验并批量删除促销活动
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            // 活动为逻辑删除,关联商品为物理删除
        }
        for (Long id : ids) {
            promotionGoodsMapper.lambda()
                .eq(MallPromotionGoods::getPromotionId, id)
                .delete();
        }
        return promotionMapper.deleteByIds(ids) > 0;
    }

    /**
     * 保存前的业务校验:西班牙语标题与封面必填、结束时间须晚于开始时间
     */
    void validPromotion(MallPromotionBo bo) {
        if (StringUtils.isBlank(bo.getTitleEs())) {
            throw new ServiceException("西班牙语活动标题不能为空");
        }
        if (bo.getCoverOssId() == null) {
            throw new ServiceException("活动封面图不能为空");
        }
        if (bo.getStartTime() == null || bo.getEndTime() == null) {
            throw new ServiceException("活动开始时间和结束时间不能为空");
        }
        if (!bo.getEndTime().isAfter(bo.getStartTime())) {
            throw new ServiceException("活动结束时间必须晚于开始时间");
        }
    }

    /**
     * 判断活动在指定时刻是否进行中:已启用且该时刻在起止时间之内(含边界)
     *
     * @param status    活动状态
     * @param startTime 活动开始时间
     * @param endTime   活动结束时间
     * @param now       判断时刻
     * @return 是否进行中
     */
    static boolean isOngoing(String status, LocalDateTime startTime, LocalDateTime endTime, LocalDateTime now) {
        return EnableStatusEnum.ENABLE.getCode().equals(status)
            && startTime != null && endTime != null
            && !now.isBefore(startTime) && !now.isAfter(endTime);
    }

    private void saveRelations(Long promotionId, List<Long> goodsIds) {
        promotionGoodsMapper.lambda()
            .eq(MallPromotionGoods::getPromotionId, promotionId)
            .delete();
        if (goodsIds == null || goodsIds.isEmpty()) {
            return;
        }
        // 去重并保持提交顺序,避免同一商品重复关联
        Set<Long> uniqueGoodsIds = new LinkedHashSet<>(goodsIds);
        List<MallPromotionGoods> relations = uniqueGoodsIds.stream().map(goodsId -> {
            MallPromotionGoods relation = new MallPromotionGoods();
            relation.setPromotionId(promotionId);
            relation.setGoodsId(goodsId);
            return relation;
        }).toList();
        promotionGoodsMapper.insertBatch(relations);
    }

    private List<Long> queryGoodsIds(Long promotionId) {
        return promotionGoodsMapper.lambda()
            .eq(MallPromotionGoods::getPromotionId, promotionId)
            .list().stream()
            .map(MallPromotionGoods::getGoodsId)
            .toList();
    }

    private void fillGoodsIds(List<MallPromotionVo> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Long> promotionIds = list.stream().map(MallPromotionVo::getPromotionId).toList();
        Map<Long, List<Long>> goodsIdMap = promotionGoodsMapper.lambda()
            .in(MallPromotionGoods::getPromotionId, promotionIds)
            .list().stream()
            .collect(Collectors.groupingBy(MallPromotionGoods::getPromotionId,
                Collectors.mapping(MallPromotionGoods::getGoodsId, Collectors.toList())));
        list.forEach(vo -> vo.setGoodsIds(goodsIdMap.getOrDefault(vo.getPromotionId(), List.of())));
    }

}
