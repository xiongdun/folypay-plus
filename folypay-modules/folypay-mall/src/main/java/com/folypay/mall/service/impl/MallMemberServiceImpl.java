package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallMember;
import com.folypay.mall.domain.bo.MallMemberBo;
import com.folypay.mall.domain.vo.MallMemberVo;
import com.folypay.mall.mapper.MallMemberMapper;
import com.folypay.mall.service.IMallMemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 客户商城偏好Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@Service
public class MallMemberServiceImpl implements IMallMemberService {

    private final MallMemberMapper memberMapper;

    /**
     * 查询当前登录客户的商城偏好
     *
     * @return 商城偏好
     */
    @Override
    public MallMemberVo queryMyPreference() {
        MallMember member = findMine();
        if (member == null) {
            return new MallMemberVo();
        }
        MallMemberVo vo = new MallMemberVo();
        vo.setMemberId(member.getMemberId());
        vo.setUserId(member.getUserId());
        vo.setLang(member.getLang());
        vo.setDefaultStoreId(member.getDefaultStoreId());
        vo.setLastLatitude(member.getLastLatitude());
        vo.setLastLongitude(member.getLastLongitude());
        vo.setLastLocateTime(member.getLastLocateTime());
        return vo;
    }

    /**
     * 保存当前登录客户的商城偏好
     *
     * @param bo 偏好内容
     * @return 是否保存成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean saveMyPreference(MallMemberBo bo) {
        MallMember member = findMine();
        boolean isNew = member == null;
        if (isNew) {
            member = new MallMember();
            member.setMemberId(IdWorker.getId());
            member.setUserId(currentUserId());
        }
        if (bo.getLang() != null) {
            member.setLang(bo.getLang());
        }
        if (bo.getDefaultStoreId() != null) {
            member.setDefaultStoreId(bo.getDefaultStoreId());
        }
        if (bo.getLastLatitude() != null && bo.getLastLongitude() != null) {
            member.setLastLatitude(bo.getLastLatitude());
            member.setLastLongitude(bo.getLastLongitude());
            member.setLastLocateTime(MallTime.now());
        }
        return isNew ? memberMapper.insert(member) > 0 : memberMapper.updateById(member) > 0;
    }

    private MallMember findMine() {
        return memberMapper.lambda()
            .eq(MallMember::getUserId, currentUserId())
            .one();
    }

    /**
     * 当前登录客户的账号ID
     */
    Long currentUserId() {
        return LoginHelper.getUserId();
    }

}
