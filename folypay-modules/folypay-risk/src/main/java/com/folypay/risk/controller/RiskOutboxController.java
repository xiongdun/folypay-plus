package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskOutboxEventBo;
import com.folypay.risk.domain.vo.RiskOutboxEventVo;
import com.folypay.risk.service.IRiskOutboxEventService;
import com.folypay.risk.service.RiskOutboxDispatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * 风险结论 Outbox 管理与人工重投接口。
 */
@Tag(name = "风险Outbox事件管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/outbox")
public class RiskOutboxController extends BaseController {

    private final IRiskOutboxEventService outboxEventService;
    private final RiskOutboxDispatchService dispatchService;

    /** 分页查询 Outbox 事件。 */
    @Operation(summary = "分页查询风险Outbox事件")
    @SaCheckPermission("risk:outbox:list")
    @GetMapping("/list")
    public R<PageResult<RiskOutboxEventVo>> list(RiskOutboxEventBo bo, PageQuery pageQuery) {
        return R.ok(outboxEventService.queryPageList(bo, pageQuery));
    }

    /** 查询单条 Outbox 事件。 */
    @Operation(summary = "查询风险Outbox事件详情")
    @SaCheckPermission("risk:outbox:query")
    @GetMapping("/{outboxId}")
    public R<RiskOutboxEventVo> getInfo(@NotNull @PathVariable Long outboxId) {
        return R.ok(outboxEventService.queryById(outboxId));
    }

    /** 人工重投失败/死信/待发布事件并立即同步发布，复用原事件编号保证幂等。 */
    @Operation(summary = "人工重投风险Outbox事件")
    @SaCheckPermission("risk:outbox:retry")
    @Log(title = "风险Outbox人工重投", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{outboxId}/replay")
    public R<RiskOutboxEventVo> replay(@NotNull @PathVariable Long outboxId) {
        dispatchService.manualReplay(outboxId, LocalDateTime.now());
        return R.ok(outboxEventService.queryById(outboxId));
    }
}
