<template>
    <div class="p-2 page-shell risk-decision-page">
        <div class="search-wrap">
            <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
                <template #header>
                    <div
                        class="panel-heading search-panel-toggle"
                        @click.stop="showSearch = !showSearch"
                    >
                        <div><h3>决策筛选</h3></div>
                    </div>
                </template>
                <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
                    <el-form-item label="请求流水号" prop="requestId">
                        <el-input
                            v-model="queryParams.requestId"
                            placeholder="请输入请求流水号"
                            clearable
                            @keyup.enter="handleQuery"
                        />
                    </el-form-item>
                    <el-form-item label="业务单据号" prop="bizNo">
                        <el-input
                            v-model="queryParams.bizNo"
                            placeholder="请输入业务单据号"
                            clearable
                            @keyup.enter="handleQuery"
                        />
                    </el-form-item>
                    <el-form-item label="处理状态" prop="processStatus">
                        <el-select
                            v-model="queryParams.processStatus"
                            placeholder="请选择处理状态"
                            clearable
                        >
                            <el-option
                                v-for="dict in risk_process_status"
                                :key="dict.value"
                                :label="dict.label"
                                :value="dict.value"
                            />
                        </el-select>
                    </el-form-item>
                    <el-form-item label="风险结果" prop="riskResult">
                        <el-select
                            v-model="queryParams.riskResult"
                            placeholder="请选择风险结果"
                            clearable
                        >
                            <el-option
                                v-for="dict in risk_result"
                                :key="dict.value"
                                :label="dict.label"
                                :value="dict.value"
                            />
                        </el-select>
                    </el-form-item>
                    <el-form-item>
                        <el-button type="primary" icon="Search" @click="handleQuery"
                            >搜索</el-button
                        >
                        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
                    </el-form-item>
                </el-form>
            </el-card>
        </div>

        <el-card shadow="hover" class="table-panel">
            <template #header>
                <div class="toolbar-shell">
                    <div class="table-heading"><h3>风险决策</h3></div>
                    <div class="toolbar-actions">
                        <right-toolbar
                            v-model:show-search="showSearch"
                            :search="false"
                            @query-table="getList"
                        />
                    </div>
                </div>
            </template>
            <el-table v-loading="loading" border class="data-table" :data="decisionList">
                <el-table-column label="决策ID" prop="decisionId" width="100" align="center" />
                <el-table-column
                    label="请求流水号"
                    prop="requestId"
                    min-width="180"
                    show-overflow-tooltip
                />
                <el-table-column
                    label="业务单据号"
                    prop="bizNo"
                    min-width="150"
                    show-overflow-tooltip
                />
                <el-table-column label="场景" prop="sceneCode" width="140">
                    <template #default="scope"
                        ><dict-tag :options="risk_scene" :value="scope.row.sceneCode"
                    /></template>
                </el-table-column>
                <el-table-column label="处理状态" prop="processStatus" width="110" align="center">
                    <template #default="scope"
                        ><dict-tag :options="risk_process_status" :value="scope.row.processStatus"
                    /></template>
                </el-table-column>
                <el-table-column label="风险结果" prop="riskResult" width="110" align="center">
                    <template #default="scope"
                        ><dict-tag :options="risk_result" :value="scope.row.riskResult"
                    /></template>
                </el-table-column>
                <el-table-column label="最终结论" width="90" align="center">
                    <template #default="scope">
                        <el-tag :type="scope.row.finalFlag === 'Y' ? 'success' : 'warning'">{{
                            scope.row.finalFlag === "Y" ? "最终" : "未决"
                        }}</el-tag>
                    </template>
                </el-table-column>
                <el-table-column label="评分/等级" width="120" align="center">
                    <template #default="scope"
                        >{{ scope.row.riskScore ?? "-" }} /
                        {{ scope.row.riskLevel || "-" }}</template
                    >
                </el-table-column>
                <el-table-column
                    label="策略版本"
                    prop="strategyVersion"
                    width="100"
                    align="center"
                />
                <el-table-column label="降级" width="110" align="center">
                    <template #default="scope">
                        <el-tag v-if="scope.row.degradeCode" type="warning">{{
                            scope.row.degradeCode
                        }}</el-tag>
                        <span v-else>-</span>
                    </template>
                </el-table-column>
                <el-table-column label="决策时间" width="170" align="center">
                    <template #default="scope">{{
                        parseTime(scope.row.decisionTime || scope.row.createTime)
                    }}</template>
                </el-table-column>
                <el-table-column label="操作" width="76" fixed="right" align="center">
                    <template #default="scope">
                        <el-tooltip content="详情" placement="top">
                            <el-button
                                v-hasPermi="['risk:decision:query']"
                                link
                                type="primary"
                                icon="View"
                                @click="handleDetail(scope.row as RiskDecisionVO)"
                            ></el-button>
                        </el-tooltip>
                    </template>
                </el-table-column>
            </el-table>
            <pagination
                v-show="total > 0"
                v-model:page="queryParams.pageNum"
                v-model:limit="queryParams.pageSize"
                :total="total"
                @pagination="getList"
            />
        </el-card>
    </div>
</template>

<script setup name="RiskDecision" lang="ts">
import { useRouter } from "vue-router";
import { listDecision } from "@/api/risk/decision";
import type { RiskDecisionQuery, RiskDecisionVO } from "@/api/risk/decision/types";
import { useLoading } from "@/hooks/async/useLoading";
import { useSearchReset } from "@/hooks/form/useSearchReset";
import { useSearchToggle } from "@/hooks/form/useSearchToggle";
import { useDict } from "@/utils/dict";
import { parseTime } from "@/utils/ruoyi";

const router = useRouter();
const { risk_process_status, risk_result, risk_scene } = toRefs<any>(
    useDict("risk_process_status", "risk_result", "risk_scene"),
);
const decisionList = ref<RiskDecisionVO[]>([]);
const total = ref(0);
const queryFormRef = ref<ElFormInstance>();
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const queryParams = ref<RiskDecisionQuery>({ pageNum: 1, pageSize: 10 });

const getList = async () => {
    await withLoading(async () => {
        const res = await listDecision(queryParams.value);
        decisionList.value = res.data?.rows || [];
        total.value = res.data?.total || 0;
    });
};

const handleQuery = () => {
    queryParams.value.pageNum = 1;
    getList();
};

const { resetQuery } = useSearchReset({
    queryFormRef,
    queryParams,
    pageNumKey: "pageNum",
    pageSizeKey: "pageSize",
    initialPageSize: 10,
    afterReset: handleQuery,
});

const handleDetail = (row: RiskDecisionVO) => {
    router.push({
        name: "RiskDecisionDetail",
        params: { decisionId: String(row.decisionId) },
        query: { archived: row.archiveStatus === "ARCHIVED" ? "1" : undefined },
    });
};

onMounted(getList);
</script>
