package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.domain.MallBanner;
import com.folypay.mall.domain.bo.MallBannerBo;
import com.folypay.mall.domain.vo.MallBannerVo;
import com.folypay.mall.enums.BannerTargetTypeEnum;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallBannerMapper;
import com.folypay.mall.service.IMallBannerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 轮播图Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class MallBannerServiceImpl implements IMallBannerService {

    private final MallBannerMapper bannerMapper;

    /**
     * 查询轮播图
     *
     * @param bannerId 主键
     * @return 轮播图
     */
    @Override
    public MallBannerVo queryById(Long bannerId) {
        return bannerMapper.selectVoById(bannerId);
    }

    /**
     * 分页查询轮播图列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 轮播图分页列表
     */
    @Override
    public PageResult<MallBannerVo> queryPageList(MallBannerBo bo, PageQuery pageQuery) {
        Page<MallBannerVo> result = bannerMapper.selectVoPage(pageQuery.build(), buildAdminQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    /**
     * 查询启用的轮播图,按显示顺序排列
     *
     * @return 启用的轮播图列表
     */
    @Override
    public List<MallBannerVo> queryEnabledList() {
        MallBannerBo bo = new MallBannerBo();
        bo.setStatus(EnableStatusEnum.ENABLE.getCode());
        return bannerMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<MallBanner> buildQueryWrapper(MallBannerBo bo) {
        return QueryBuilder.lambda(MallBanner.class)
            .likeIfText(MallBanner::getTitleEs, bo.getTitleEs())
            .eqIfText(MallBanner::getStatus, bo.getStatus())
            .orderByAsc(MallBanner::getSortOrder)
            .orderByDesc(MallBanner::getBannerId)
            .build();
    }

    private LambdaQueryWrapper<MallBanner> buildAdminQueryWrapper(MallBannerBo bo) {
        return QueryBuilder.lambda(MallBanner.class)
            .likeIfText(MallBanner::getTitleEs, bo.getTitleEs())
            .eqIfText(MallBanner::getStatus, bo.getStatus())
            .orderByDesc(MallBanner::getBannerId)
            .build();
    }

    /**
     * 新增轮播图
     *
     * @param bo 轮播图
     * @return 是否新增成功
     */
    @Override
    public Boolean insertByBo(MallBannerBo bo) {
        MallBanner add = MapstructUtils.convert(bo, MallBanner.class);
        fillDefault(add);
        boolean flag = bannerMapper.insert(add) > 0;
        if (flag) {
            bo.setBannerId(add.getBannerId());
        }
        return flag;
    }

    /**
     * 修改轮播图
     *
     * @param bo 轮播图
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(MallBannerBo bo) {
        MallBanner update = MapstructUtils.convert(bo, MallBanner.class);
        fillDefault(update);
        return bannerMapper.updateById(update) > 0;
    }

    /**
     * 校验并批量删除轮播图
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            // 轮播图为逻辑删除,停用或删除均不影响历史数据
        }
        return bannerMapper.deleteByIds(ids) > 0;
    }

    private void fillDefault(MallBanner banner) {
        if (StringUtils.isBlank(banner.getStatus())) {
            banner.setStatus(EnableStatusEnum.ENABLE.getCode());
        }
        if (StringUtils.isBlank(banner.getTargetType())) {
            banner.setTargetType(BannerTargetTypeEnum.NONE.getCode());
        }
        if (banner.getSortOrder() == null) {
            banner.setSortOrder(0);
        }
    }

}
