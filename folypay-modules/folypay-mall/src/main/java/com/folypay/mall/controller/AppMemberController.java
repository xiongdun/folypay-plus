package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.MallMemberBo;
import com.folypay.mall.domain.vo.MallMemberVo;
import com.folypay.mall.service.IMallMemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 对客商城偏好接口(需登录;客户的界面语言/常用门店/最近定位随账号保存)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/member")
public class AppMemberController extends BaseController {

    private final IMallMemberService memberService;

    /**
     * 我的商城偏好
     */
    @SaCheckLogin
    @GetMapping("/preference")
    public R<MallMemberVo> preference() {
        return R.ok(memberService.queryMyPreference());
    }

    /**
     * 保存我的商城偏好(只更新提交的字段)
     */
    @SaCheckLogin
    @PutMapping("/preference")
    public R<Void> savePreference(@RequestBody MallMemberBo bo) {
        return toAjax(memberService.saveMyPreference(bo));
    }

}
