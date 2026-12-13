package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.domain.MallCategory;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.bo.MallCategoryBo;
import com.folypay.mall.domain.vo.MallCategoryVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallCategoryMapper;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.service.IMallCategoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 商品分类Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class MallCategoryServiceImpl implements IMallCategoryService {

    /**
     * 一级分类的上级分类ID
     */
    private static final long ROOT_PARENT_ID = 0L;

    private final MallCategoryMapper categoryMapper;
    private final MallGoodsMapper goodsMapper;

    /**
     * 查询商品分类
     *
     * @param categoryId 主键
     * @return 商品分类
     */
    @Override
    public MallCategoryVo queryById(Long categoryId) {
        return categoryMapper.selectVoById(categoryId);
    }

    /**
     * 查询商品分类列表
     *
     * @param bo 查询条件
     * @return 商品分类列表
     */
    @Override
    public List<MallCategoryVo> queryList(MallCategoryBo bo) {
        return categoryMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<MallCategory> buildQueryWrapper(MallCategoryBo bo) {
        return QueryBuilder.lambda(MallCategory.class)
            .likeIfText(MallCategory::getNameEs, bo.getNameEs())
            .eqIfPresent(MallCategory::getParentId, bo.getParentId())
            .eqIfText(MallCategory::getStatus, bo.getStatus())
            .orderByAsc(MallCategory::getParentId)
            .orderByAsc(MallCategory::getSortOrder)
            .orderByAsc(MallCategory::getCategoryId)
            .build();
    }

    /**
     * 新增商品分类
     *
     * @param bo 商品分类
     * @return 是否新增成功
     */
    @Override
    public Boolean insertByBo(MallCategoryBo bo) {
        long parentId = resolveParentId(bo.getParentId());
        // 校验在前,保证层级不合法时不写入任何数据
        validParentLevel(parentId, null);
        MallCategory add = MapstructUtils.convert(bo, MallCategory.class);
        add.setParentId(parentId);
        if (StringUtils.isBlank(add.getStatus())) {
            add.setStatus(EnableStatusEnum.ENABLE.getCode());
        }
        if (add.getSortOrder() == null) {
            add.setSortOrder(0);
        }
        boolean flag = categoryMapper.insert(add) > 0;
        if (flag) {
            bo.setCategoryId(add.getCategoryId());
        }
        return flag;
    }

    /**
     * 修改商品分类
     *
     * @param bo 商品分类
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(MallCategoryBo bo) {
        long parentId = resolveParentId(bo.getParentId());
        validParentLevel(parentId, bo.getCategoryId());
        MallCategory update = MapstructUtils.convert(bo, MallCategory.class);
        update.setParentId(parentId);
        return categoryMapper.updateById(update) > 0;
    }

    /**
     * 校验并批量删除商品分类
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            for (Long id : ids) {
                if (hasChildren(id)) {
                    throw new ServiceException("删除失败,该分类下存在二级分类");
                }
                if (hasGoods(id)) {
                    throw new ServiceException("删除失败,该分类下存在商品");
                }
            }
        }
        return categoryMapper.deleteByIds(ids) > 0;
    }

    /**
     * 校验上级分类层级:分类最多两级,二级分类不能再作为上级
     *
     * @param parentId 上级分类ID
     * @param selfId   当前分类ID,新增时为空
     */
    void validParentLevel(long parentId, Long selfId) {
        if (parentId == ROOT_PARENT_ID) {
            return;
        }
        if (selfId != null && selfId == parentId) {
            throw new ServiceException("上级分类不能选择自身");
        }
        MallCategory parent = categoryMapper.selectById(parentId);
        if (parent == null) {
            throw new ServiceException("上级分类不存在");
        }
        if (parent.getParentId() != null && parent.getParentId() != ROOT_PARENT_ID) {
            throw new ServiceException("分类最多两级,不能在二级分类下新增分类");
        }
        // 已有二级分类的一级分类不能再调整为二级分类,否则会出现第三级
        if (selfId != null && hasChildren(selfId)) {
            throw new ServiceException("分类最多两级,该分类下存在二级分类,不能调整为二级分类");
        }
    }

    private long resolveParentId(Long parentId) {
        return parentId == null ? ROOT_PARENT_ID : parentId;
    }

    private boolean hasChildren(Long categoryId) {
        return categoryMapper.lambda()
            .eq(MallCategory::getParentId, categoryId)
            .exists();
    }

    private boolean hasGoods(Long categoryId) {
        return goodsMapper.lambda()
            .eq(MallGoods::getCategoryId, categoryId)
            .exists();
    }

}
