package com.folypay.resource.controller;

import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.R;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.common.web.core.BaseController;
import com.folypay.resource.domain.vo.SysMessageBoxVo;
import com.folypay.resource.service.ISysMessageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 消息记录控制器
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/message")
public class SysMessageController extends BaseController {

    private final ISysMessageService messageService;

    /**
     * get box
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @GetMapping("/box")
    public R<SysMessageBoxVo> getBox() {
        return R.ok(messageService.queryMessageBox(LoginHelper.getUserId()));
    }
}
