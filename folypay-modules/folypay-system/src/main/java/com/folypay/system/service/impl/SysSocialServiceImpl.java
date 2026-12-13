package com.folypay.system.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.system.domain.SysSocial;
import com.folypay.system.domain.bo.SysSocialBo;
import com.folypay.system.domain.vo.SysSocialVo;
import com.folypay.system.mapper.SysSocialMapper;
import com.folypay.system.service.ISysSocialService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 社会化关系Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class SysSocialServiceImpl extends ServiceImpl<SysSocialMapper, SysSocial> implements ISysSocialService {

    private final SysSocialMapper socialMapper;

    /**
     * 根据ID查询社会化关系
     *
     * @param id 社会化关系的唯一标识符
     * @return 返回与给定ID对应的SysSocialVo对象，如果未找到则返回null
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public SysSocialVo queryById(String id) {
        return socialMapper.selectVoById(id);
    }

    /**
     * 查询社会化关系列表
     *
     * @param bo 用于过滤查询条件的SysSocialBo对象
     * @return 返回符合条件的SysSocialVo对象列表
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysSocialVo> queryList(SysSocialBo bo) {
        return socialMapper.lambda()
            .eqIfPresent(SysSocial::getUserId, bo.getUserId())
            .eqIfText(SysSocial::getAuthId, bo.getAuthId())
            .eqIfText(SysSocial::getSource, bo.getSource())
            .voList();
    }

    /**
     * 根据用户ID查询社会化关系列表
     *
     * @param userId 用户的唯一标识符
     * @return 返回与给定用户ID相关联的SysSocialVo对象列表
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysSocialVo> queryListByUserId(Long userId) {
        return socialMapper.lambda().eq(SysSocial::getUserId, userId).voList();
    }

    /**
     * 新增授权关系
     *
     * @param bo 包含新增授权关系信息的SysSocialBo对象
     * @return 返回新增操作的结果，成功返回true，失败返回false
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Boolean insertByBo(SysSocialBo bo) {
        SysSocial add = MapstructUtils.convert(bo, SysSocial.class);
        validEntityBeforeSave(add);
        boolean flag = socialMapper.insert(add) > 0;
        if (flag) {
            if (add != null) {
                bo.setId(add.getId());
            } else {
                return false;
            }
        }
        return flag;
    }

    /**
     * 更新社会化关系
     *
     * @param bo 包含更新信息的SysSocialBo对象
     * @return 返回更新操作的结果，成功返回true，失败返回false
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Boolean updateByBo(SysSocialBo bo) {
        SysSocial update = MapstructUtils.convert(bo, SysSocial.class);
        validEntityBeforeSave(update);
        return socialMapper.updateById(update) > 0;
    }

    /**
     * 保存前的数据校验
     */
    private void validEntityBeforeSave(SysSocial entity) {
        //TODO 做一些数据校验,如唯一约束
    }

    /**
     * 删除社会化关系信息
     *
     * @param id 要删除的社会化关系的唯一标识符
     * @return 返回删除操作的结果，成功返回true，失败返回false
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Boolean deleteWithValidById(Long id) {
        return socialMapper.deleteById(id) > 0;
    }

    /**
     * 根据认证ID查询社会化关系和用户信息
     *
     * @param authId 认证ID
     * @return 返回包含SysSocial和用户信息的SysSocialVo对象列表
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysSocialVo> selectByAuthId(String authId) {
        return socialMapper.lambda().eq(SysSocial::getAuthId, authId).voList();
    }

}
