<template>
    <div class="p-2 page-shell risk-list-page">
        <div class="search-wrap">
            <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
                <template #header
                    ><div
                        class="panel-heading search-panel-toggle"
                        @click="showSearch = !showSearch"
                    >
                        <h3>名单筛选</h3>
                    </div></template
                >
                <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
                    <el-form-item label="名单类型" prop="listType"
                        ><el-select v-model="queryParams.listType" clearable
                            ><el-option
                                v-for="item in listTypeOptions"
                                :key="item.value"
                                :label="item.label"
                                :value="item.value" /></el-select
                    ></el-form-item>
                    <el-form-item label="对象类型" prop="subjectType"
                        ><el-select v-model="queryParams.subjectType" clearable
                            ><el-option
                                v-for="item in subjectTypeOptions"
                                :key="item.value"
                                :label="item.label"
                                :value="item.value" /></el-select
                    ></el-form-item>
                    <el-form-item label="对象检索哈希" prop="subjectHash"
                        ><el-input
                            v-model="queryParams.subjectHash"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item label="来源编码" prop="sourceCode"
                        ><el-input
                            v-model="queryParams.sourceCode"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item
                        ><el-button type="primary" icon="Search" @click="handleQuery"
                            >搜索</el-button
                        ><el-button icon="Refresh" @click="resetQuery"
                            >重置</el-button
                        ></el-form-item
                    >
                </el-form>
            </el-card>
        </div>

        <el-card shadow="hover" class="table-panel">
            <template #header
                ><div class="toolbar-shell">
                    <div class="table-heading"><h3>黑白灰名单</h3></div>
                    <div class="toolbar-actions">
                        <el-button
                            v-hasPermi="['risk:list:add']"
                            type="primary"
                            plain
                            icon="Plus"
                            @click="handleAdd"
                            >新增名单</el-button
                        ><right-toolbar
                            v-model:show-search="showSearch"
                            :search="false"
                            @query-table="getList"
                        />
                    </div></div
            ></template>
            <el-alert
                title="名单匹配使用决策时点的有效版本；敏感对象值仅授权角色可见，检索优先使用哈希。"
                type="info"
                :closable="false"
                class="mb-3"
            />
            <el-table v-loading="loading" :data="entryList" border class="data-table">
                <el-table-column label="名单类型" width="110"
                    ><template #default="scope"
                        ><el-tag :type="listTypeTagType(scope.row.listType)">{{
                            listTypeLabel(scope.row.listType)
                        }}</el-tag></template></el-table-column
                ><el-table-column label="对象类型" prop="subjectType" width="100" /><el-table-column
                    label="对象值"
                    min-width="170"
                    ><template #default="scope">{{
                        maskSensitiveValue(scope.row.subjectValue, "SENSITIVE", canViewSensitive)
                    }}</template></el-table-column
                ><el-table-column
                    label="检索哈希"
                    prop="subjectHash"
                    min-width="160"
                    show-overflow-tooltip
                /><el-table-column label="来源" min-width="150"
                    ><template #default="scope"
                        >{{ scope.row.sourceType || "-" }} / {{ scope.row.sourceCode }}</template
                    ></el-table-column
                ><el-table-column label="原因码" prop="reasonCode" width="130" /><el-table-column
                    label="原因"
                    prop="reason"
                    min-width="170"
                    show-overflow-tooltip
                /><el-table-column label="版本" prop="listVersion" width="110" /><el-table-column
                    label="策略动作"
                    prop="strategyAction"
                    width="110"
                /><el-table-column label="生效时间" width="165"
                    ><template #default="scope">{{
                        parseTime(scope.row.effectiveTime)
                    }}</template></el-table-column
                ><el-table-column label="失效时间" width="165"
                    ><template #default="scope">{{
                        parseTime(scope.row.expireTime)
                    }}</template></el-table-column
                ><el-table-column label="状态" width="100"
                    ><template #default="scope"
                        ><el-tag :type="entryStatusTagType(scope.row.entryStatus)">{{
                            entryStatusLabel(scope.row.entryStatus)
                        }}</el-tag></template></el-table-column
                >
                <el-table-column
                    label="操作"
                    width="95"
                    fixed="right"
                    align="center"
                    class-name="small-padding fixed-width"
                    ><template #default="scope"
                        ><el-tooltip content="编辑" placement="top"
                            ><el-button
                                v-hasPermi="['risk:list:edit']"
                                link
                                type="primary"
                                icon="Edit"
                                @click="handleEdit(scope.row as RiskListEntryVO)"
                        /></el-tooltip>
                        <el-tooltip content="删除" placement="top"
                            ><el-button
                                v-hasPermi="['risk:list:remove']"
                                link
                                type="danger"
                                icon="Delete"
                                @click="handleDelete(scope.row as RiskListEntryVO)"
                        /></el-tooltip></template
                    ></el-table-column
                >
            </el-table>
            <pagination
                v-show="total > 0"
                v-model:page="queryParams.pageNum"
                v-model:limit="queryParams.pageSize"
                :total="total"
                @pagination="getList"
            />
        </el-card>

        <el-dialog
            v-model="entryDialog.visible"
            :title="entryDialog.title"
            width="760px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-alert
                v-if="entryForm.entryId && !canViewSensitive"
                title="当前角色不能查看或修改原对象值；留空时由服务端保留原值。"
                type="warning"
                :closable="false"
                class="mb-3"
            />
            <el-form ref="entryFormRef" :model="entryForm" :rules="rules" label-width="110px">
                <el-row :gutter="16"
                    ><el-col :span="12"
                        ><el-form-item label="名单类型" prop="listType"
                            ><el-select v-model="entryForm.listType"
                                ><el-option
                                    v-for="item in listTypeOptions"
                                    :key="item.value"
                                    :label="item.label"
                                    :value="item.value" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="对象类型" prop="subjectType"
                            ><el-select v-model="entryForm.subjectType"
                                ><el-option
                                    v-for="item in subjectTypeOptions"
                                    :key="item.value"
                                    :label="item.label"
                                    :value="item.value" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="对象原值" prop="subjectValue"
                            ><el-input
                                v-model="entryForm.subjectValue"
                                type="password"
                                show-password
                                :disabled="!!entryForm.entryId && !canViewSensitive"
                                autocomplete="off" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="对象哈希"
                            ><el-input
                                v-model="entryForm.subjectHash"
                                placeholder="留空时按对象原值生成 SHA-256"
                                :disabled="
                                    !!entryForm.entryId && !canViewSensitive
                                " /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="来源类型" prop="sourceType"
                            ><el-select v-model="entryForm.sourceType"
                                ><el-option
                                    v-for="item in sourceTypeOptions"
                                    :key="item.value"
                                    :label="item.label"
                                    :value="item.value" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="来源编码" prop="sourceCode"
                            ><el-input v-model="entryForm.sourceCode" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="来源记录ID"
                            ><el-input v-model="entryForm.sourceRecordId" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="名单版本" prop="listVersion"
                            ><el-input v-model="entryForm.listVersion" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="原因码" prop="reasonCode"
                            ><el-input v-model="entryForm.reasonCode" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="策略动作" prop="strategyAction"
                            ><el-select v-model="entryForm.strategyAction"
                                ><el-option label="通过" value="PASS" /><el-option
                                    label="拒绝"
                                    value="REJECT" /><el-option
                                    label="人工复审"
                                    value="MANUAL" /><el-option
                                    label="无动作"
                                    value="NONE" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="生效时间" prop="effectiveTime"
                            ><el-date-picker
                                v-model="entryForm.effectiveTime"
                                type="datetime"
                                value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="失效时间"
                            ><el-date-picker
                                v-model="entryForm.expireTime"
                                type="datetime"
                                value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="状态"
                            ><el-select v-model="entryForm.entryStatus"
                                ><el-option label="生效" value="ACTIVE" /><el-option
                                    label="停用"
                                    value="INACTIVE" /></el-select></el-form-item></el-col
                ></el-row>
                <el-form-item label="原因说明"
                    ><el-input v-model="entryForm.reason" type="textarea" :rows="3" /></el-form-item
                ><el-form-item label="备注"
                    ><el-input v-model="entryForm.remark" type="textarea" :rows="2"
                /></el-form-item>
            </el-form>
            <template #footer
                ><el-button @click="closeEntryDialog">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitForm"
                    >保存</el-button
                ></template
            >
        </el-dialog>
    </div>
</template>

<script setup name="RiskList" lang="ts">
import {
    addRiskEntry,
    deleteRiskEntry,
    getRiskEntry,
    listRiskEntry,
    updateRiskEntry,
} from "@/api/risk/list";
import type { RiskListEntryForm, RiskListEntryVO, RiskListQuery } from "@/api/risk/list/types";
import { useLoading } from "@/hooks/async/useLoading";
import { useFormDialog } from "@/hooks/dialog/useFormDialog";
import { useSearchReset } from "@/hooks/form/useSearchReset";
import { useSearchToggle } from "@/hooks/form/useSearchToggle";
import auth from "@/plugins/auth";
import modal from "@/plugins/modal";
import { parseTime } from "@/utils/ruoyi";
import { maskSensitiveValue } from "@/views/risk/riskBusiness";

const listTypeOptions = [
    { label: "黑名单", value: "BLACK", tagType: "danger" as const },
    { label: "灰名单", value: "GRAY", tagType: "warning" as const },
    { label: "白名单", value: "WHITE", tagType: "success" as const },
];
const subjectTypeOptions = [
    { label: "客户", value: "CUSTOMER" },
    { label: "证件", value: "DOCUMENT" },
    { label: "身份标识", value: "IDENTITY" },
    { label: "手机号", value: "PHONE" },
    { label: "设备", value: "DEVICE" },
    { label: "银行账户", value: "BANK_ACCOUNT" },
    { label: "IP 地址", value: "IP" },
    { label: "地址", value: "ADDRESS" },
    { label: "门店", value: "STORE" },
    { label: "联系人", value: "CONTACT" },
];
const sourceTypeOptions = [
    { label: "人工录入", value: "MANUAL" },
    { label: "外部来源", value: "EXTERNAL" },
    { label: "策略回流", value: "STRATEGY" },
    { label: "监管来源", value: "REGULATORY" },
];
const entryStatusOptions = [
    { label: "生效", value: "ACTIVE", tagType: "success" as const },
    { label: "停用", value: "INACTIVE", tagType: "info" as const },
    { label: "已过期", value: "EXPIRED", tagType: "warning" as const },
];
const listTypeLabel = (value?: string) =>
    listTypeOptions.find((item) => item.value === value)?.label || value || "-";
const listTypeTagType = (value?: string) =>
    listTypeOptions.find((item) => item.value === value)?.tagType || "info";
const entryStatusLabel = (value?: string) =>
    entryStatusOptions.find((item) => item.value === value)?.label || value || "-";
const entryStatusTagType = (value?: string) =>
    entryStatusOptions.find((item) => item.value === value)?.tagType || "info";
const queryFormRef = ref<ElFormInstance>();
const entryFormRef = ref<ElFormInstance>();
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const entryList = ref<RiskListEntryVO[]>([]);
const total = ref(0);
const buttonLoading = ref(false);
const canViewSensitive = computed(() => auth.hasPermi("risk:list:sensitive"));
const queryParams = ref<RiskListQuery>({ pageNum: 1, pageSize: 10 });
const initialForm: RiskListEntryForm = {
    listType: "BLACK",
    subjectType: "CUSTOMER",
    subjectValue: "",
    subjectHash: "",
    sourceType: "MANUAL",
    sourceCode: "",
    reasonCode: "",
    listVersion: "",
    strategyAction: "MANUAL",
    effectiveTime: "",
    entryStatus: "ACTIVE",
};
const entryForm = ref<RiskListEntryForm>({ ...initialForm });
const {
    dialog: entryDialog,
    openDialog: openEntryDialog,
    showDialog: showEntryDialog,
    closeDialog: closeEntryDialog,
} = useFormDialog({ form: entryForm, formRef: entryFormRef, initialFormData: initialForm });
const rules = {
    listType: [{ required: true, message: "名单类型不能为空", trigger: "change" }],
    subjectType: [{ required: true, message: "对象类型不能为空", trigger: "change" }],
    sourceType: [{ required: true, message: "来源类型不能为空", trigger: "change" }],
    sourceCode: [{ required: true, message: "来源编码不能为空", trigger: "blur" }],
    reasonCode: [{ required: true, message: "原因码不能为空", trigger: "blur" }],
    listVersion: [{ required: true, message: "名单版本不能为空", trigger: "blur" }],
    strategyAction: [{ required: true, message: "策略动作不能为空", trigger: "change" }],
    effectiveTime: [{ required: true, message: "生效时间不能为空", trigger: "change" }],
};

const getList = async () => {
    await withLoading(async () => {
        const res = await listRiskEntry(queryParams.value);
        entryList.value = res.data?.rows || [];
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
const handleAdd = () => openEntryDialog("新增名单");
const handleEdit = async (row: RiskListEntryVO) => {
    const res = await getRiskEntry(row.entryId);
    entryForm.value = { ...initialForm, ...res.data };
    if (!canViewSensitive.value) {
        entryForm.value.subjectValue = undefined;
        entryForm.value.subjectHash = undefined;
    }
    showEntryDialog("编辑名单");
};
const submitForm = async () => {
    await entryFormRef.value?.validate();
    if (!entryForm.value.entryId && !entryForm.value.subjectValue?.trim()) {
        modal.msgError("新增名单时对象原值不能为空");
        return;
    }
    buttonLoading.value = true;
    try {
        if (entryForm.value.entryId) await updateRiskEntry(entryForm.value);
        else await addRiskEntry(entryForm.value);
        modal.msgSuccess("保存成功");
        closeEntryDialog();
        await getList();
    } finally {
        buttonLoading.value = false;
    }
};
const handleDelete = async (row: RiskListEntryVO) => {
    await modal.confirm(`确认删除名单记录 ${row.entryId}？历史决策证据不会被删除。`);
    await deleteRiskEntry(row.entryId);
    modal.msgSuccess("删除成功");
    await getList();
};
onMounted(getList);
</script>
