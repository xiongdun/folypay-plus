<template>
    <div class="p-2 page-shell">
        <el-card shadow="hover">
            <template #header>
                <div class="table-heading"><h3>内部勾结监控</h3></div>
            </template>
            <el-alert
                title="门店与员工经手指标偏离仅作为预警线索；样本默认脱敏，敏感查看由服务端独立授权控制。"
                type="info"
                :closable="false"
                class="mb-3"
            />
            <el-button
                v-hasPermi="['risk:insider:review']"
                type="primary"
                class="mb-3"
                @click="load"
                >刷新预警</el-button
            >
            <el-table v-loading="loading" :data="alerts" border>
                <el-table-column label="预警编号" prop="alertNo" min-width="160" />
                <el-table-column label="主体类型" prop="subjectType" width="120" />
                <el-table-column label="主体哈希" prop="subjectRefHash" min-width="160" />
                <el-table-column label="等级" prop="alertLevel" width="90" />
                <el-table-column label="状态" prop="alertStatus" width="120" />
                <el-table-column label="复核状态" prop="reviewStatus" width="130" />
                <el-table-column label="通过率/坏账率偏离" width="180">
                    <template #default="scope">
                        {{ scope.row.passRateDeviation ?? "-" }} / {{ scope.row.badDebtRateDeviation ?? "-" }}
                    </template>
                </el-table-column>
                <el-table-column label="操作" width="220" fixed="right">
                    <template #default="scope">
                        <el-button
                            v-hasPermi="['risk:insider:query']"
                            link
                            type="primary"
                            @click="detail(scope.row as RiskInsiderAlertVO)"
                            >查看</el-button
                        >
                        <el-button
                            v-hasPermi="['risk:insider:review']"
                            link
                            type="warning"
                            @click="claim(scope.row as RiskInsiderAlertVO)"
                            >认领</el-button
                        >
                    </template>
                </el-table-column>
            </el-table>
        </el-card>
        <el-drawer v-model="visible" title="预警详情" size="60%">
            <template v-if="detailData">
                <el-alert
                    :title="detailData.sensitiveMasked ? '样本已脱敏展示' : '样本已授权查看'"
                    :type="detailData.sensitiveMasked ? 'warning' : 'success'"
                    :closable="false"
                    class="mb-3"
                />
                <el-descriptions :column="2" border>
                    <el-descriptions-item label="门店">{{ detailData.alert?.storeRefHash || "-" }}</el-descriptions-item>
                    <el-descriptions-item label="员工">{{ detailData.alert?.employeeRefHash || "-" }}</el-descriptions-item>
                    <el-descriptions-item label="复核结论">{{ detailData.alert?.reviewResult || "-" }}</el-descriptions-item>
                    <el-descriptions-item label="复核意见">{{ detailData.alert?.reviewOpinion || "-" }}</el-descriptions-item>
                </el-descriptions>
                <el-table :data="detailData.samples || []" border class="mt-3">
                    <el-table-column label="脱敏样本 JSON" prop="maskedSummary" show-overflow-tooltip />
                </el-table>
            </template>
        </el-drawer>
    </div>
</template>

<script setup lang="ts">
import { claimInsiderAlert, getInsiderAlert, listInsiderAlerts } from "@/api/risk/fraud";
import type { RiskInsiderAlertDetailVO, RiskInsiderAlertVO } from "@/api/risk/fraud/types";
import modal from "@/plugins/modal";

const loading = ref(false);
const alerts = ref<RiskInsiderAlertVO[]>([]);
const visible = ref(false);
const detailData = ref<RiskInsiderAlertDetailVO>();

const load = async () => {
    loading.value = true;
    try {
        const res = await listInsiderAlerts({ pageNum: 1, pageSize: 50 });
        alerts.value = res.data?.rows || [];
    } finally {
        loading.value = false;
    }
};
const detail = async (row: RiskInsiderAlertVO) => {
    const res = await getInsiderAlert(row.alertId);
    detailData.value = res.data;
    visible.value = true;
};
const claim = async (row: RiskInsiderAlertVO) => {
    await modal.confirm(`确认认领预警 ${row.alertNo}？`);
    await claimInsiderAlert(row.alertId);
    modal.msgSuccess("已认领");
    await load();
};
onMounted(load);
</script>
