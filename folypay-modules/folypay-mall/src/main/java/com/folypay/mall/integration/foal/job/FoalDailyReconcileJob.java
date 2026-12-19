package com.folypay.mall.integration.foal.job;

import cn.hutool.core.convert.Convert;
import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.service.FoalReconcileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.ZoneId;

/** 按业务日执行 FOAL 商品、订单、交付和统计对账。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "foalDailyReconcileJob")
public class FoalDailyReconcileJob {

    private final FoalReconcileService reconcileService;
    private final FoalIntegrationProperties properties;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        if (!properties.isEnabled()) {
            return ExecuteResult.success("FOAL disabled");
        }
        ZoneId zone = ZoneId.of(properties.getReconcile().getZoneId());
        String parameter = Convert.toStr(jobArgs == null ? null : jobArgs.getJobParams());
        LocalDate date = StringUtils.hasText(parameter) ? LocalDate.parse(parameter.trim())
            : LocalDate.now(zone).minusDays(1);
        int differences = reconcileService.reconcile(date);
        return ExecuteResult.success("FOAL reconcile date=" + date + ", differences=" + differences);
    }
}
