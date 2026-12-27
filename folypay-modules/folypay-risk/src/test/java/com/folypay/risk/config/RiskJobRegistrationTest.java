package com.folypay.risk.config;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.folypay.risk.job.RiskActionReconcileJob;
import com.folypay.risk.job.RiskDecisionArchiveJob;
import com.folypay.risk.job.RiskDecisionRecoveryJob;
import com.folypay.risk.job.RiskListDimensionImportJob;
import com.folypay.risk.job.RiskListLifecycleJob;
import com.folypay.risk.job.RiskModelMonitoringJob;
import com.folypay.risk.job.RiskOutboxPublishJob;
import com.folypay.risk.job.RiskReviewTimeoutJob;
import com.folypay.risk.job.RiskSampleLabelMaturityJob;
import com.folypay.risk.job.RiskVariableQualityJob;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** risk SnailJob 任务登记清单，防止异步决策改造遗漏既有任务或恢复任务。 */
class RiskJobRegistrationTest {

    @Test
    void registersAllRiskJobsWithExpectedExecutorNames() {
        Map<Class<?>, String> expected = new LinkedHashMap<>();
        expected.put(RiskOutboxPublishJob.class, "riskOutboxPublishJob");
        expected.put(RiskDecisionRecoveryJob.class, "riskDecisionRecoveryJob");
        expected.put(RiskReviewTimeoutJob.class, "riskReviewTimeoutJob");
        expected.put(RiskActionReconcileJob.class, "riskActionReconcileJob");
        expected.put(RiskDecisionArchiveJob.class, "riskDecisionArchiveJob");
        expected.put(RiskModelMonitoringJob.class, "riskModelMonitoringJob");
        expected.put(RiskListLifecycleJob.class, "riskListLifecycleJob");
        expected.put(RiskVariableQualityJob.class, "riskVariableQualityJob");
        expected.put(RiskSampleLabelMaturityJob.class, "riskSampleLabelMaturityJob");
        expected.put(RiskListDimensionImportJob.class, "riskListDimensionImportJob");
        expected.forEach((jobClass, name) -> {
            JobExecutor annotation = jobClass.getAnnotation(JobExecutor.class);
            assertEquals(name, annotation == null ? null : annotation.name(), jobClass.getSimpleName());
        });
    }
}
