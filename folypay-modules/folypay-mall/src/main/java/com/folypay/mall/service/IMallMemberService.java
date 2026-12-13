package com.folypay.mall.service;

import com.folypay.mall.domain.bo.MallMemberBo;
import com.folypay.mall.domain.vo.MallMemberVo;

/**
 * 客户商城偏好Service接口(登录客户的界面语言/常用门店/最近定位)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IMallMemberService {

    /**
     * 查询当前登录客户的商城偏好,尚无偏好记录时返回空偏好
     *
     * @return 商城偏好
     */
    MallMemberVo queryMyPreference();

    /**
     * 保存当前登录客户的商城偏好,没有记录时新建
     *
     * @param bo 偏好内容,只更新提交的字段
     * @return 是否保存成功
     */
    Boolean saveMyPreference(MallMemberBo bo);
}
