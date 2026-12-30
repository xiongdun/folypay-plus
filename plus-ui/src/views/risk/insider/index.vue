<template>
    <div class="p-2 page-shell">
        <el-card shadow="hover" class="table-panel">
            <template #header>
                <div class="toolbar-shell">
                    <div class="table-heading"><h3>内部勾结监控</h3></div>
                    <div class="toolbar-actions">
                        <span v-hasPermi="['risk:insider:review']">
                            <right-toolbar
                                :search="false"
                                @query-table="load"
                            />
                        </span>
                    </div>
                </div>
            </template>
            <el-alert
                title="门店与员工经手指标偏离仅作为预警线索；样本默认脱敏，敏感查看由服务端独立授权控制。"
                type="info"
                :closable="false"
                class="mb-3"
            />
            <el-table v-loading="loading" :data="alerts" border class="data-table">
                <el-table-column label="预警编号" prop="alertNo" min-width="160" />
                <el-table-column label="主体类型" prop="subjectType" width="120" />
                <el-table-column label="主体哈希" prop="subjectRefHash" min-width="160" />
                <el-table-column label="等级" width="90">
                    <template #default="scope">
                        {{ labelOf(alertLevelMap, scope.row.alertLevel) }}
                    </template>
                </el-table-column>
                <el-table-column label="状态" width="120">
                    <template #default="scope">
                        {{ labelOf(alertStatusMap, scope.row.alertStatus) }}
                    </template>
                </el-table-column>
                <el-table-column label="复核状态" width="130">
                    <template #default="scope">
                        {{ labelOf(reviewStatusMap, scope.row.reviewStatus) }}
                    </template>
                </el-table-column>
                <el-table-column label="通过率/坏账率偏离" width="180">
                    <template #default="scope">
                        {{ scope.row.passRateDeviation ?? "-" }} / {{ scope.row.badDebtRateDeviation ?? "-" }}
                    </template>
                </el-table-column>
                <el-table-column
                    label="操作"
                    width="95"
                    fixed="right"
                    align="center"
                    class-name="small-padding fixed-width"
                >
                    <template #default="scope">
                        <el-tooltip content="查看" placement="top">
                            <el-button
                                v-hasPermi="['risk:insider:query']"
                                link
                                type="primary"
                                icon="View"
                                @click="detail(scope.row as RiskInsiderAlertVO)"
                            />
                        </el-tooltip>
                        <el-tooltip content="认领" placement="top">
                            <el-button
                                v-hasPermi="['risk:insider:review']"
                                link
                                type="warning"
                                icon="User"
                                @click="claim(scope.row as RiskInsiderAlertVO)"
                            />
                        </el-tooltip>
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
                    <el-descriptions-item label="复核结论">
                        {{ labelOf(reviewStatusMap, detailData.alert?.reviewResult) }}
                    </el-descriptions-item>
                    <el-descriptions-item label="复核意见">{{ detailData.alert?.reviewOpinion || "-" }}</el-descriptions-item>
                </el-descriptions>
                <el-table :data="detailData.samples || []" border class="mt-3">
                    <el-table-column
                        v-for="(_, key) in detailData.samples?.[0] || {}"
                        :key="String(key)"
                        :label="String(key)"
                        :prop="String(key)"
                        show-overflow-tooltip
                    />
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
const alertLevelMap: Record<string, string> = { HIGH: "高", MEDIUM: "中", LOW: "低" };
const alertStatusMap: Record<string, string> = { OPEN: "待处理", CLOSED: "已关闭" };
const reviewStatusMap: Record<string, string> = {
    PENDING: "待认领",
    CLAIMED: "已认领",
    CONFIRMED: "确认勾结",
    DISMISSED: "排除误报",
};
const labelOf = (map: Record<string, string>, value?: string) => (value ? map[value] || value : "-");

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
