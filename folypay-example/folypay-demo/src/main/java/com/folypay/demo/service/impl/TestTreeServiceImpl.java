package com.folypay.demo.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.demo.domain.TestTree;
import com.folypay.demo.domain.bo.TestTreeBo;
import com.folypay.demo.domain.vo.TestTreeVo;
import com.folypay.demo.mapper.TestTreeMapper;
import com.folypay.demo.service.ITestTreeService;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 测试树表Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
// @DS("slave") // 切换从库查询
/**
 * TestTreeServiceImpl 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class TestTreeServiceImpl extends ServiceImpl<TestTreeMapper, TestTree> implements ITestTreeService {

    private final TestTreeMapper treeMapper;

    /**
     * query by id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public TestTreeVo queryById(Long id) {
        return treeMapper.selectVoById(id);
    }

    // @DS("slave") // 切换从库查询
    /**
     * query list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<TestTreeVo> queryList(TestTreeBo bo) {
        LambdaQueryWrapper<TestTree> lqw = buildQueryWrapper(bo);
        return treeMapper.selectVoList(lqw);
    }

    private LambdaQueryWrapper<TestTree> buildQueryWrapper(TestTreeBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryWrapper<TestTree> lqw = Wrappers.lambdaQuery();
        lqw.eq(bo.getDeptId() != null, TestTree::getDeptId, bo.getDeptId());
        lqw.eq(bo.getUserId() != null, TestTree::getUserId, bo.getUserId());
        lqw.like(StringUtils.isNotBlank(bo.getTreeName()), TestTree::getTreeName, bo.getTreeName());
        lqw.between(params.get("beginCreateTime") != null && params.get("endCreateTime") != null,
            TestTree::getCreateTime, params.get("beginCreateTime"), params.get("endCreateTime"));
        lqw.orderByAsc(TestTree::getId);
        return lqw;
    }

    /**
     * insert by bo
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Boolean insertByBo(TestTreeBo bo) {
        TestTree add = BeanUtil.toBean(bo, TestTree.class);
        validEntityBeforeSave(add);
        boolean flag = treeMapper.insert(add) > 0;
        if (flag) {
            bo.setId(add.getId());
        }
        return flag;
    }

    /**
     * update by bo
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Boolean updateByBo(TestTreeBo bo) {
        TestTree update = BeanUtil.toBean(bo, TestTree.class);
        validEntityBeforeSave(update);
        return treeMapper.updateById(update) > 0;
    }

    /**
     * 保存前的数据校验
     *
     * @param entity 实体类数据
     */
    private void validEntityBeforeSave(TestTree entity) {
        //TODO 做一些数据校验,如唯一约束
    }

    /**
     * delete with valid by ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            //TODO 做一些业务上的校验,判断是否需要校验
        }
        return treeMapper.deleteByIds(ids) > 0;
    }
}
