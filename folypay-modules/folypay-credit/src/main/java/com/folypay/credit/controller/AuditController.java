package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.service.IAuditService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 审计回放 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/audit")
public class AuditController extends BaseController {

    private final IAuditService auditService;

    /**
     * 按业务单据回放全链路留痕(节点执行/审批/状态变更/额度流水/催收)
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:audit:trace")
    @GetMapping("/trace/{bizType}/{bizNo}")
    public R<Map<String, Object>> trace(@PathVariable String bizType, @PathVariable String bizNo) {
        return R.ok(auditService.trace(bizType, bizNo));
    }

}
