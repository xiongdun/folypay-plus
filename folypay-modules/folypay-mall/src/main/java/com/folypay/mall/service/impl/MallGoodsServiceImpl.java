package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.bo.MallGoodsBo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.service.IMallGoodsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;

/**
 * 商品Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class MallGoodsServiceImpl implements IMallGoodsService {

    private static final String DEFAULT_CURRENCY = "MXN";
    private static final String FLAG_NO = "0";

    private final MallGoodsMapper goodsMapper;

    /**
     * 查询商品
     *
     * @param goodsId 主键
     * @return 商品
     */
    @Override
    public MallGoodsVo queryById(Long goodsId) {
        return goodsMapper.selectVoById(goodsId);
    }

    /**
     * 分页查询商品列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 商品分页列表
     */
    @Override
    public PageResult<MallGoodsVo> queryPageList(MallGoodsBo bo, PageQuery pageQuery) {
        Page<MallGoodsVo> result = goodsMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    private LambdaQueryWrapper<MallGoods> buildQueryWrapper(MallGoodsBo bo) {
        return QueryBuilder.lambda(MallGoods.class)
            .likeIfText(MallGoods::getNameEs, bo.getNameEs())
            .eqIfText(MallGoods::getGoodsCode, bo.getGoodsCode())
            .eqIfPresent(MallGoods::getCategoryId, bo.getCategoryId())
            .eqIfText(MallGoods::getStatus, bo.getStatus())
            .eqIfText(MallGoods::getIsHot, bo.getIsHot())
            .orderByAsc(MallGoods::getSortOrder)
            .orderByDesc(MallGoods::getGoodsId)
            .build();
    }

    /**
     * 新增商品
     *
     * @param bo 商品
     * @return 是否新增成功
     */
    @Override
    public Boolean insertByBo(MallGoodsBo bo) {
        // 校验在前,保证数据不合法时不写入任何数据
        validGoods(bo);
        MallGoods add = MapstructUtils.convert(bo, MallGoods.class);
        if (StringUtils.isBlank(add.getCurrency())) {
            add.setCurrency(DEFAULT_CURRENCY);
        }
        if (add.getStockQuantity() == null) {
            add.setStockQuantity(0);
        }
        if (StringUtils.isBlank(add.getStatus())) {
            add.setStatus(GoodsStatusEnum.OFF_SHELF.getCode());
        }
        if (StringUtils.isBlank(add.getIsHot())) {
            add.setIsHot(FLAG_NO);
        }
        if (add.getSortOrder() == null) {
            add.setSortOrder(0);
        }
        boolean flag = goodsMapper.insert(add) > 0;
        if (flag) {
            bo.setGoodsId(add.getGoodsId());
        }
        return flag;
    }

    /**
     * 修改商品
     *
     * @param bo 商品
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(MallGoodsBo bo) {
        validGoods(bo);
        MallGoods update = MapstructUtils.convert(bo, MallGoods.class);
        return goodsMapper.updateById(update) > 0;
    }

    /**
     * 校验并批量删除商品
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            // 商品为逻辑删除,历史订单明细不受影响
        }
        return goodsMapper.deleteByIds(ids) > 0;
    }

    /**
     * 保存前的业务校验:西班牙语名称必填、售价与库存不为负、划线价不低于售价、封面图必填、商品编码唯一
     */
    void validGoods(MallGoodsBo bo) {
        if (StringUtils.isBlank(bo.getNameEs())) {
            throw new ServiceException("西班牙语商品名不能为空");
        }
        if (bo.getPrice() == null || bo.getPrice().signum() < 0) {
            throw new ServiceException("售价不能为空且不能为负数");
        }
        if (bo.getOriginalPrice() != null && bo.getOriginalPrice().compareTo(bo.getPrice()) < 0) {
            throw new ServiceException("划线价不能低于售价");
        }
        if (bo.getStockQuantity() == null || bo.getStockQuantity() < 0) {
            throw new ServiceException("库存数量不能为空且不能为负数");
        }
        if (bo.getCoverOssId() == null) {
            throw new ServiceException("商品封面图不能为空");
        }
        if (StringUtils.isNotBlank(bo.getGoodsCode()) && !checkGoodsCodeUnique(bo)) {
            throw new ServiceException("商品编码已存在");
        }
    }

    private boolean checkGoodsCodeUnique(MallGoodsBo bo) {
        return !goodsMapper.lambda()
            .eq(MallGoods::getGoodsCode, bo.getGoodsCode())
            .neIfPresent(MallGoods::getGoodsId, bo.getGoodsId())
            .exists();
    }

}
