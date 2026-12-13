package com.folypay.system.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.constant.SystemConstants;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StreamUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.LambdaQueryBuilder;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.system.domain.SysPost;
import com.folypay.system.domain.SysUserPost;
import com.folypay.system.domain.bo.SysPostBo;
import com.folypay.system.domain.vo.SysPostVo;
import com.folypay.system.mapper.SysDeptMapper;
import com.folypay.system.mapper.SysPostMapper;
import com.folypay.system.mapper.SysUserPostMapper;
import com.folypay.system.service.ISysPostService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 岗位信息 服务层处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class SysPostServiceImpl extends ServiceImpl<SysPostMapper, SysPost> implements ISysPostService {

    private final SysPostMapper postMapper;
    private final SysDeptMapper deptMapper;
    private final SysUserPostMapper userPostMapper;

    /**
     * 分页查询岗位列表
     *
     * @param post      查询条件
     * @param pageQuery 分页参数
     * @return 岗位分页列表
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<SysPostVo> selectPagePostList(SysPostBo post, PageQuery pageQuery) {
        Page<SysPostVo> page = postMapper.selectPagePostList(pageQuery.build(), buildQueryWrapper(post));
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * 查询岗位信息集合
     *
     * @param post 岗位信息
     * @return 岗位信息集合
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysPostVo> selectPostList(SysPostBo post) {
        return postMapper.selectVoList(buildQueryWrapper(post));
    }

    /**
     * 查询用户所属岗位组
     *
     * @param userId 用户ID
     * @return 岗位ID
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysPostVo> selectPostsByUserId(Long userId) {
        return postMapper.selectPostsByUserId(userId);
    }

    /**
     * 根据查询条件构建查询包装器
     *
     * @param bo 查询条件对象
     * @return 构建好的查询包装器
     */
    private Wrapper<SysPost> buildQueryWrapper(SysPostBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryBuilder<SysPost> wrapper = QueryBuilder.lambda(SysPost.class)
            .likeIfText(SysPost::getPostCode, bo.getPostCode())
            .likeIfText(SysPost::getPostCategory, bo.getPostCategory())
            .likeIfText(SysPost::getPostName, bo.getPostName())
            .eqIfText(SysPost::getStatus, bo.getStatus())
            .betweenParams(SysPost::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(SysPost::getPostSort);
        if (ObjectUtil.isNotNull(bo.getDeptId())) {
            //优先单部门搜索
            wrapper.eq(SysPost::getDeptId, bo.getDeptId());
        } else if (ObjectUtil.isNotNull(bo.getBelongDeptId())) {
            //部门树搜索
            wrapper.and(x -> {
                List<Long> deptIds = deptMapper.selectDeptAndChildById(bo.getBelongDeptId());
                x.in(SysPost::getDeptId, deptIds);
            });
        }
        return wrapper.build();
    }

    /**
     * 查询所有岗位
     *
     * @return 岗位列表
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysPostVo> selectPostAll() {
        return postMapper.lambda().voList();
    }

    /**
     * 通过岗位ID查询岗位信息
     *
     * @param postId 岗位ID
     * @return 角色对象信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public SysPostVo selectPostById(Long postId) {
        return postMapper.selectVoById(postId);
    }

    /**
     * 根据用户ID获取岗位选择框列表
     *
     * @param userId 用户ID
     * @return 选中岗位ID列表
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<Long> selectPostListByUserId(Long userId) {
        List<SysPostVo> list = postMapper.selectPostsByUserId(userId);
        return StreamUtils.toList(list, SysPostVo::getPostId);
    }

    /**
     * 通过岗位ID串查询岗位
     *
     * @param postIds 岗位id串
     * @return 岗位列表信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysPostVo> selectPostByIds(List<Long> postIds) {
        return postMapper.lambda()
            .select(SysPost::getPostId, SysPost::getPostName, SysPost::getPostCode)
            .eq(SysPost::getStatus, SystemConstants.NORMAL)
            .inIfNotEmpty(SysPost::getPostId, postIds)
            .voList();
    }

    /**
     * 校验岗位名称是否唯一
     *
     * @param post 岗位信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean checkPostNameUnique(SysPostBo post) {
        boolean exist = postMapper.lambda()
            .eq(SysPost::getPostName, post.getPostName())
            .eq(SysPost::getDeptId, post.getDeptId())
            .neIfPresent(SysPost::getPostId, post.getPostId())
            .exists();
        return !exist;
    }

    /**
     * 校验岗位编码是否唯一
     *
     * @param post 岗位信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean checkPostCodeUnique(SysPostBo post) {
        boolean exist = postMapper.lambda()
            .eq(SysPost::getPostCode, post.getPostCode())
            .neIfPresent(SysPost::getPostId, post.getPostId())
            .exists();
        return !exist;
    }

    /**
     * 通过岗位ID查询岗位使用数量
     *
     * @param postId 岗位ID
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public long countUserPostById(Long postId) {
        return userPostMapper.lambda().eq(SysUserPost::getPostId, postId).count();
    }

    /**
     * 通过部门ID查询岗位使用数量
     *
     * @param deptId 部门id
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public long countPostByDeptId(Long deptId) {
        return postMapper.lambda().eq(SysPost::getDeptId, deptId).count();
    }

    /**
     * 删除岗位信息
     *
     * @param postId 岗位ID
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public int deletePostById(Long postId) {
        return postMapper.deleteById(postId);
    }

    /**
     * 批量删除岗位信息
     *
     * @param postIds 需要删除的岗位ID
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public int deletePostByIds(List<Long> postIds) {
        List<SysPost> list = postMapper.selectByIds(postIds);
        for (SysPost post : list) {
            if (this.countUserPostById(post.getPostId()) > 0) {
                throw new ServiceException("{}已分配，不能删除!", post.getPostName());
            }
        }
        return postMapper.deleteByIds(postIds);
    }

    /**
     * 新增保存岗位信息
     *
     * @param bo 岗位信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public int insertPost(SysPostBo bo) {
        SysPost post = MapstructUtils.convert(bo, SysPost.class);
        return postMapper.insert(post);
    }

    /**
     * 修改保存岗位信息
     *
     * @param bo 岗位信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public int updatePost(SysPostBo bo) {
        SysPost post = MapstructUtils.convert(bo, SysPost.class);
        return postMapper.updateById(post);
    }
}
