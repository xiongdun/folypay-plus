package com.folypay.credit.config;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.folypay.credit.job.CreditBehaviorParseJob;
import com.folypay.credit.job.CreditBehaviorRetentionJob;
import com.folypay.credit.job.CreditRiskDecisionReconcileJob;
import com.folypay.credit.job.CreditRiskEventOutboxJob;
import com.folypay.credit.job.CreditRiskOutboxJob;
import com.folypay.credit.job.IdentityCallbackRecoveryJob;
import com.folypay.credit.job.MallNotifyOutboxJob;
import com.folypay.credit.job.PaymentDailyReconcileJob;
import com.folypay.credit.job.PaymentRecoveryJob;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** credit SnailJob 任务登记清单，确保补偿与对账任务全部保留。 */
class CreditJobRegistrationTest {

    @Test
    void registersAllCreditJobsWithExpectedExecutorNames() {
        Map<Class<?>, String> expected = new LinkedHashMap<>();
        expected.put(CreditRiskOutboxJob.class, "creditRiskOutboxJob");
        expected.put(CreditRiskDecisionReconcileJob.class, "creditRiskDecisionReconcileJob");
        expected.put(CreditRiskEventOutboxJob.class, "creditRiskEventOutboxJob");
        expected.put(MallNotifyOutboxJob.class, "mallNotifyOutboxJob");
        expected.put(IdentityCallbackRecoveryJob.class, "creditIdentityCallbackRecoveryJob");
        expected.put(PaymentRecoveryJob.class, "creditPaymentRecoveryJob");
        expected.put(PaymentDailyReconcileJob.class, "creditPaymentDailyReconcileJob");
        expected.put(CreditBehaviorParseJob.class, "creditBehaviorParseJob");
        expected.put(CreditBehaviorRetentionJob.class, "creditBehaviorRetentionJob");
        expected.forEach((jobClass, name) -> {
            JobExecutor annotation = jobClass.getAnnotation(JobExecutor.class);
            assertEquals(name, annotation == null ? null : annotation.name(), jobClass.getSimpleName());
        });
    }
}
