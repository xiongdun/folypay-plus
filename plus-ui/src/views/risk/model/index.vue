<template>
    <div class="p-2 page-shell risk-model-page">
        <div class="search-wrap">
            <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
                <template #header
                    ><div
                        class="panel-heading search-panel-toggle"
                        @click="showSearch = !showSearch"
                    >
                        <h3>模型筛选</h3>
                    </div></template
                >
                <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
                    <el-form-item label="模型编码" prop="modelCode"
                        ><el-input
                            v-model="queryParams.modelCode"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item label="模型名称" prop="modelName"
                        ><el-input
                            v-model="queryParams.modelName"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item label="适用场景" prop="sceneCode"
                        ><el-select v-model="queryParams.sceneCode" clearable
                            ><el-option
                                v-for="dict in risk_scene"
                                :key="dict.value"
                                :label="dict.label"
                                :value="dict.value" /></el-select
                    ></el-form-item>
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
                    <div class="table-heading"><h3>模型登记</h3></div>
                    <div class="toolbar-actions">
                        <el-button
                            v-hasPermi="['risk:model:add']"
                            type="primary"
                            plain
                            icon="Plus"
                            @click="handleAdd"
                            >登记模型</el-button
                        ><right-toolbar
                            v-model:show-search="showSearch"
                            :search="false"
                            @query-table="getList"
                        />
                    </div></div
            ></template>
            <el-table
                v-loading="loading"
                :data="modelList"
                border
                class="data-table"
                highlight-current-row
                row-key="modelId"
                @row-click="selectModel"
            >
                <el-table-column
                    label="模型编码"
                    prop="modelCode"
                    min-width="150"
                /><el-table-column
                    label="模型名称"
                    prop="modelName"
                    min-width="150"
                /><el-table-column
                    label="用途"
                    prop="modelPurpose"
                    min-width="180"
                    show-overflow-tooltip
                /><el-table-column label="场景" prop="sceneCode" width="140" /><el-table-column
                    label="算法"
                    prop="algorithmType"
                    width="110"
                /><el-table-column
                    label="当前版本"
                    prop="currentVersion"
                    width="100"
                /><el-table-column
                    label="冠军版本ID"
                    prop="championVersionId"
                    width="110"
                /><el-table-column label="状态" prop="modelStatus" width="100" />
                <el-table-column
                    label="操作"
                    width="125"
                    fixed="right"
                    align="center"
                    class-name="small-padding fixed-width"
                    ><template #default="scope"
                        ><el-tooltip content="编辑" placement="top"
                            ><el-button
                                v-hasPermi="['risk:model:edit']"
                                link
                                type="primary"
                                icon="Edit"
                                @click.stop="handleEdit(scope.row as RiskModelVO)"
                        /></el-tooltip>
                        <el-tooltip content="登记版本" placement="top"
                            ><el-button
                                v-hasPermi="['risk:model:add']"
                                link
                                type="primary"
                                icon="Plus"
                                @click.stop="handleAddVersion(scope.row as RiskModelVO)"
                        /></el-tooltip>
                        <el-tooltip content="版本管理" placement="top"
                            ><el-button
                                v-hasPermi="['risk:model:query']"
                                link
                                type="primary"
                                icon="View"
                                @click.stop="selectModel(scope.row as RiskModelVO)"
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

        <el-card v-if="selectedModel" shadow="never" class="mt-3">
            <template #header
                ><div class="toolbar-shell">
                    <div>
                        <strong>{{ selectedModel.modelName }}</strong
                        ><span class="ml-2">{{ selectedModel.modelCode }}</span>
                    </div>
                    <el-button
                        v-hasPermi="['risk:model:add']"
                        type="primary"
                        plain
                        icon="Plus"
                        @click="handleAddVersion(selectedModel)"
                        >登记模型版本</el-button
                    >
                </div></template
            >
            <el-alert
                title="验证记录按版本独立追加；批准前再次核验制品哈希，批准后才能部署，退役不删除历史证据。"
                type="info"
                :closable="false"
                class="mb-3"
            />
            <el-table v-loading="historyLoading" :data="versionList" border class="data-table">
                <el-table-column type="expand"
                    ><template #default="scope"
                        ><el-descriptions :column="3" border class="p-3"
                            ><el-descriptions-item label="验证编号">{{
                                latestValidation(scope.row as RiskModelVersionVO)?.validationNo ||
                                "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="验证人ID">{{
                                latestValidation(scope.row as RiskModelVersionVO)?.validatorId ||
                                "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="独立性">{{
                                latestValidation(scope.row as RiskModelVersionVO)
                                    ?.independentFlag || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="OOT">{{
                                latestValidation(scope.row as RiskModelVersionVO)?.ootStatus || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="区分度"
                                >{{
                                    latestValidation(scope.row as RiskModelVersionVO)
                                        ?.discriminationStatus || "-"
                                }}
                                /
                                {{
                                    latestValidation(scope.row as RiskModelVersionVO)
                                        ?.discriminationMetric ?? "-"
                                }}</el-descriptions-item
                            ><el-descriptions-item label="稳定性"
                                >{{
                                    latestValidation(scope.row as RiskModelVersionVO)
                                        ?.stabilityStatus || "-"
                                }}
                                /
                                {{
                                    latestValidation(scope.row as RiskModelVersionVO)
                                        ?.stabilityMetric ?? "-"
                                }}</el-descriptions-item
                            ><el-descriptions-item label="校准">{{
                                latestValidation(scope.row as RiskModelVersionVO)
                                    ?.calibrationStatus || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="解释性">{{
                                latestValidation(scope.row as RiskModelVersionVO)
                                    ?.explainabilityStatus || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="公平性">{{
                                latestValidation(scope.row as RiskModelVersionVO)?.fairnessStatus ||
                                "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="验证结论" :span="3">{{
                                latestValidation(scope.row as RiskModelVersionVO)?.conclusion || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="批准人ID">{{
                                scope.row.approvedBy || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="审批意见" :span="2">{{
                                scope.row.approvalOpinion || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="退役原因" :span="3">{{
                                scope.row.retireReason || "-"
                            }}</el-descriptions-item></el-descriptions
                        ></template
                    ></el-table-column
                >
                <el-table-column label="版本" prop="versionNo" width="80" /><el-table-column
                    label="制品URI"
                    prop="artifactUri"
                    min-width="180"
                    show-overflow-tooltip
                /><el-table-column
                    label="SHA-256"
                    prop="artifactHash"
                    min-width="160"
                    show-overflow-tooltip
                /><el-table-column
                    label="变量集"
                    prop="variableSetVersion"
                    width="100"
                /><el-table-column label="Y定义ID" prop="yDefId" width="90" /><el-table-column
                    label="综合验证"
                    width="100"
                    ><template #default="scope">{{
                        latestValidation(scope.row as RiskModelVersionVO)?.validationStatus ||
                        "未验证"
                    }}</template></el-table-column
                ><el-table-column
                    label="版本状态"
                    prop="versionStatus"
                    width="100"
                /><el-table-column
                    label="审批状态"
                    prop="approvalStatus"
                    width="100"
                /><el-table-column label="部署时间" width="165"
                    ><template #default="scope">{{
                        parseTime(scope.row.deployedTime)
                    }}</template></el-table-column
                >
                <el-table-column
                    label="操作"
                    width="220"
                    fixed="right"
                    align="center"
                    class-name="small-padding fixed-width"
                    ><template #default="scope"
                        ><el-tooltip
                            v-if="scope.row.versionStatus === 'DRAFT'"
                            content="编辑"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:model:edit']"
                                link
                                type="primary"
                                icon="Edit"
                                @click="handleEditVersion(scope.row as RiskModelVersionVO)"
                        /></el-tooltip>
                        <el-tooltip content="独立验证" placement="top"
                            ><el-button
                                v-hasPermi="['risk:model:add']"
                                link
                                type="primary"
                                icon="DocumentChecked"
                                @click="openValidation(scope.row as RiskModelVersionVO)"
                        /></el-tooltip>
                        <el-tooltip
                            v-if="scope.row.versionStatus !== 'DEPLOYED'"
                            content="批准并部署"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:model:deploy']"
                                link
                                type="success"
                                icon="CircleCheck"
                                @click="openApproval('DEPLOY', scope.row as RiskModelVersionVO)"
                        /></el-tooltip>
                        <el-tooltip
                            v-if="scope.row.approvalStatus === 'PENDING'"
                            content="驳回"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:model:deploy']"
                                link
                                type="danger"
                                icon="CircleClose"
                                @click="rejectVersion(scope.row as RiskModelVersionVO)"
                        /></el-tooltip>
                        <el-tooltip
                            v-if="scope.row.versionStatus === 'APPROVED'"
                            content="标记备用"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:model:deploy']"
                                link
                                type="warning"
                                icon="Star"
                                @click="standbyVersion(scope.row as RiskModelVersionVO)"
                        /></el-tooltip>
                        <el-tooltip
                            v-if="scope.row.versionStatus === 'DEPLOYED'"
                            content="授权退役"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:model:retire']"
                                link
                                type="danger"
                                icon="TurnOff"
                                @click="openApproval('RETIRE', scope.row as RiskModelVersionVO)"
                        /></el-tooltip></template
                    ></el-table-column
                >
            </el-table>
        </el-card>

        <el-dialog
            v-model="modelDialog.visible"
            :title="modelDialog.title"
            width="700px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-form ref="modelFormRef" :model="modelForm" :rules="modelRules" label-width="110px"
                ><el-form-item label="模型编码" prop="modelCode"
                    ><el-input
                        v-model="modelForm.modelCode"
                        :disabled="!!modelForm.modelId" /></el-form-item
                ><el-form-item label="模型名称" prop="modelName"
                    ><el-input v-model="modelForm.modelName" /></el-form-item
                ><el-form-item label="适用场景" prop="sceneCode"
                    ><el-select v-model="modelForm.sceneCode"
                        ><el-option
                            v-for="dict in risk_scene"
                            :key="dict.value"
                            :label="dict.label"
                            :value="dict.value" /></el-select></el-form-item
                ><el-form-item label="算法类型" prop="algorithmType"
                    ><el-select v-model="modelForm.algorithmType"
                        ><el-option label="配置化评分卡" value="SCORECARD" /><el-option
                            label="PMML"
                            value="PMML" /><el-option
                            label="远程模型服务"
                            value="ML_SERVICE" /></el-select></el-form-item
                ><el-form-item label="负责人ID"
                    ><el-input v-model="modelForm.ownerId" type="number" :min="1" /></el-form-item
                ><el-form-item label="模型用途" prop="modelPurpose"
                    ><el-input
                        v-model="modelForm.modelPurpose"
                        type="textarea"
                        :rows="2" /></el-form-item
                ><el-form-item label="模型说明"
                    ><el-input
                        v-model="modelForm.description"
                        type="textarea"
                        :rows="3"
                        maxlength="1000" /></el-form-item
            ></el-form>
            <template #footer
                ><el-button @click="closeModelDialog">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitModel"
                    >保存</el-button
                ></template
            >
        </el-dialog>

        <el-dialog
            v-model="versionDialog.visible"
            :title="versionDialog.title"
            width="850px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-form
                ref="versionFormRef"
                :model="versionForm"
                :rules="versionRules"
                label-width="130px"
                ><el-row :gutter="16"
                    ><el-col :span="12"
                        ><el-form-item label="版本号"
                            ><el-input
                                v-model="versionForm.versionNo"
                                placeholder="留空自动递增" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="算法类型" prop="algorithmType"
                            ><el-input v-model="versionForm.algorithmType" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="变量集ID" prop="variableSetId"
                            ><el-input
                                v-model="versionForm.variableSetId"
                                type="number" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="变量集版本" prop="variableSetVersion"
                            ><el-input
                                v-model="versionForm.variableSetVersion" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="Y定义ID" prop="yDefId"
                            ><el-input
                                v-model="versionForm.yDefId"
                                type="number" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="制品类型" prop="artifactType"
                            ><el-select v-model="versionForm.artifactType"
                                ><el-option label="JSON" value="JSON" /><el-option
                                    label="PMML"
                                    value="PMML" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="开发负责人ID" prop="developerId"
                            ><el-input
                                v-model="versionForm.developerId"
                                type="number" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="引擎版本" prop="engineVersion"
                            ><el-input
                                v-model="
                                    versionForm.engineVersion
                                " /></el-form-item></el-col></el-row
                ><el-form-item label="制品URI" prop="artifactUri"
                    ><el-input v-model="versionForm.artifactUri" /></el-form-item
                ><el-form-item label="制品SHA-256" prop="artifactHash"
                    ><el-input v-model="versionForm.artifactHash" /></el-form-item
                ><el-form-item label="制品内容" prop="configJson"
                    ><el-input
                        v-model="versionForm.configJson"
                        type="textarea"
                        :rows="8"
                        class="code-input" /></el-form-item
                ><el-form-item label="训练范围JSON"
                    ><el-input
                        v-model="versionForm.trainingScope"
                        type="textarea"
                        :rows="2" /></el-form-item
                ><el-row :gutter="16"
                    ><el-col :span="12"
                        ><el-form-item label="训练开始时间" prop="trainingStartTime"
                            ><el-date-picker
                                v-model="versionForm.trainingStartTime"
                                type="datetime"
                                value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="训练结束时间" prop="trainingEndTime"
                            ><el-date-picker
                                v-model="versionForm.trainingEndTime"
                                type="datetime"
                                value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col
                ></el-row>
                <el-form-item label="训练样本数"
                    ><el-input-number
                        v-model="versionForm.trainingSampleCount"
                        :min="0" /></el-form-item
            ></el-form>
            <template #footer
                ><el-button @click="closeVersionDialog">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitVersion"
                    >保存版本</el-button
                ></template
            >
        </el-dialog>

        <el-dialog
            v-model="validationVisible"
            title="模型独立验证"
            width="900px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-alert
                title="服务端按 validatorId 与版本 developerId 校验独立性；OOT、区分度、稳定性、校准、解释性和公平性均纳入发布门禁。"
                type="warning"
                :closable="false"
                class="mb-3"
            />
            <el-form :model="validationForm" label-width="130px"
                ><el-row :gutter="16"
                    ><el-col :span="12"
                        ><el-form-item label="验证编号" required
                            ><el-input
                                v-model="validationForm.validationNo" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="验证类型" required
                            ><el-select v-model="validationForm.validationType"
                                ><el-option label="独立验证" value="INDEPENDENT" /><el-option
                                    label="跨时间验证"
                                    value="OOT" /><el-option
                                    label="效果验证"
                                    value="PERFORMANCE" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="验证人员ID" required
                            ><el-input
                                v-model="validationForm.validatorId"
                                type="number" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="OOT标志"
                            ><el-radio-group v-model="validationForm.ootFlag"
                                ><el-radio value="Y">是</el-radio
                                ><el-radio value="N">否</el-radio></el-radio-group
                            ></el-form-item
                        ></el-col
                    ><el-col :span="12"
                        ><el-form-item label="样本开始时间"
                            ><el-date-picker
                                v-model="validationForm.sampleStartTime"
                                type="datetime"
                                value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="样本结束时间"
                            ><el-date-picker
                                v-model="validationForm.sampleEndTime"
                                type="datetime"
                                value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="样本数"
                            ><el-input-number
                                v-model="validationForm.sampleCount"
                                :min="0" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="综合状态"
                            ><el-select v-model="validationForm.validationStatus"
                                ><el-option label="通过" value="PASSED" /><el-option
                                    label="不通过"
                                    value="FAILED" /><el-option
                                    label="草稿"
                                    value="DRAFT" /></el-select></el-form-item></el-col
                    ><el-col :span="8"
                        ><el-form-item label="区分度指标"
                            ><el-input-number
                                v-model="validationForm.discriminationMetric"
                                :precision="4" /></el-form-item></el-col
                    ><el-col :span="8"
                        ><el-form-item label="稳定性PSI"
                            ><el-input-number
                                v-model="validationForm.stabilityMetric"
                                :min="0"
                                :precision="4" /></el-form-item></el-col
                    ><el-col :span="8"
                        ><el-form-item label="校准误差"
                            ><el-input-number
                                v-model="validationForm.calibrationMetric"
                                :min="0"
                                :precision="4" /></el-form-item></el-col></el-row
                ><el-form-item label="样本范围JSON" required
                    ><el-input
                        v-model="validationForm.sampleScope"
                        type="textarea"
                        :rows="2"
                        class="code-input" /></el-form-item
                ><el-form-item label="完整指标JSON" required
                    ><el-input
                        v-model="validationForm.metricsJson"
                        type="textarea"
                        :rows="4"
                        class="code-input" /></el-form-item
                ><el-row :gutter="12"
                    ><el-col v-for="field in validationStatusFields" :key="field.key" :span="8"
                        ><el-form-item :label="field.label" required
                            ><el-select v-model="validationForm[field.key]"
                                ><el-option label="通过" value="PASSED" /><el-option
                                    label="不通过"
                                    value="FAILED" /><el-option
                                    label="待验证"
                                    value="PENDING" /></el-select></el-form-item></el-col></el-row
                ><el-form-item label="报告URI"
                    ><el-input v-model="validationForm.reportUri" /></el-form-item
                ><el-form-item label="报告SHA-256"
                    ><el-input v-model="validationForm.reportHash" /></el-form-item
                ><el-form-item label="验证结论" required
                    ><el-input
                        v-model="validationForm.conclusion"
                        type="textarea"
                        :rows="3" /></el-form-item
            ></el-form>
            <template #footer
                ><el-button @click="validationVisible = false">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitValidation"
                    >保存验证记录</el-button
                ></template
            >
        </el-dialog>

        <el-dialog
            v-model="approvalVisible"
            :title="approvalAction === 'DEPLOY' ? '模型批准与部署' : '模型授权退役'"
            width="620px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-alert
                :title="
                    approvalAction === 'DEPLOY'
                        ? '先批准版本并核验制品原文，再调用部署接口；任一步失败都不会伪报部署成功。'
                        : '退役仅停止新调用，历史制品、验证和决策证据继续保留。'
                "
                type="warning"
                :closable="false"
                class="mb-3"
            />
            <el-form label-width="110px"
                ><el-form-item
                    :label="approvalAction === 'DEPLOY' ? '批准人ID' : '授权人ID'"
                    required
                    ><el-input v-model="approvalForm.approverId" type="number" /></el-form-item
                ><el-form-item
                    :label="approvalAction === 'DEPLOY' ? '审批意见' : '退役原因'"
                    required
                    ><el-input
                        v-model="approvalForm.opinion"
                        type="textarea"
                        :rows="4" /></el-form-item
                ><el-form-item v-if="approvalAction === 'DEPLOY'" label="制品原文" required
                    ><el-input
                        v-model="approvalForm.artifactContent"
                        type="textarea"
                        :rows="9"
                        class="code-input" /></el-form-item
            ></el-form>
            <template #footer
                ><el-button @click="approvalVisible = false">取消</el-button
                ><el-button
                    :type="approvalAction === 'DEPLOY' ? 'primary' : 'danger'"
                    :loading="buttonLoading"
                    @click="submitApproval"
                    >{{ approvalAction === "DEPLOY" ? "批准并部署" : "确认退役" }}</el-button
                ></template
            >
        </el-dialog>
    </div>
</template>

<script setup name="RiskModel" lang="ts">
import {
    addModel,
    addModelValidation,
    addModelVersion,
    approveModelVersion,
    deployModelVersion,
    getModel,
    getModelValidationHistory,
    getModelVersionHistory,
    listModel,
    rejectModelVersion,
    retireModelVersion,
    standbyModelVersion,
    updateModel,
    updateModelValidation,
    updateModelVersion,
} from "@/api/risk/model";
import type {
    RiskModelApprovalForm,
    RiskModelForm,
    RiskModelQuery,
    RiskModelVO,
    RiskModelValidationForm,
    RiskModelValidationVO,
    RiskModelVersionForm,
    RiskModelVersionVO,
} from "@/api/risk/model/types";
import { useLoading } from "@/hooks/async/useLoading";
import { useFormDialog } from "@/hooks/dialog/useFormDialog";
import { useSearchReset } from "@/hooks/form/useSearchReset";
import { useSearchToggle } from "@/hooks/form/useSearchToggle";
import modal from "@/plugins/modal";
import { useDict } from "@/utils/dict";
import { parseTime } from "@/utils/ruoyi";

const { risk_scene } = toRefs<any>(useDict("risk_scene"));
const queryFormRef = ref<ElFormInstance>();
const modelFormRef = ref<ElFormInstance>();
const versionFormRef = ref<ElFormInstance>();
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const modelList = ref<RiskModelVO[]>([]);
const versionList = ref<RiskModelVersionVO[]>([]);
const validationMap = ref<Record<string, RiskModelValidationVO>>({});
const selectedModel = ref<RiskModelVO>();
const total = ref(0);
const historyLoading = ref(false);
const buttonLoading = ref(false);
const queryParams = ref<RiskModelQuery>({ pageNum: 1, pageSize: 10 });
const initialModel: RiskModelForm = {
    modelCode: "",
    modelName: "",
    modelPurpose: "",
    sceneCode: "",
    algorithmType: "SCORECARD",
};
const modelForm = ref<RiskModelForm>({ ...initialModel });
const {
    dialog: modelDialog,
    openDialog: openModelDialog,
    showDialog: showModelDialog,
    closeDialog: closeModelDialog,
} = useFormDialog({ form: modelForm, formRef: modelFormRef, initialFormData: initialModel });
const initialVersion: RiskModelVersionForm = {
    modelId: "",
    algorithmType: "SCORECARD",
    variableSetId: "",
    variableSetVersion: "",
    yDefId: "",
    artifactType: "JSON",
    artifactUri: "",
    artifactHash: "",
    engineVersion: "engine-1.0",
    configJson: "{}",
    developerId: "",
    trainingStartTime: "",
    trainingEndTime: "",
};
const versionForm = ref<RiskModelVersionForm>({ ...initialVersion });
const {
    dialog: versionDialog,
    openDialog: openVersionDialog,
    showDialog: showVersionDialog,
    closeDialog: closeVersionDialog,
} = useFormDialog({ form: versionForm, formRef: versionFormRef, initialFormData: initialVersion });
const modelRules = {
    modelCode: [{ required: true, message: "模型编码不能为空", trigger: "blur" }],
    modelName: [{ required: true, message: "模型名称不能为空", trigger: "blur" }],
    modelPurpose: [{ required: true, message: "模型用途不能为空", trigger: "blur" }],
    sceneCode: [{ required: true, message: "适用场景不能为空", trigger: "change" }],
    algorithmType: [{ required: true, message: "算法类型不能为空", trigger: "change" }],
};
const versionRules = {
    algorithmType: [{ required: true, message: "算法类型不能为空", trigger: "blur" }],
    variableSetId: [{ required: true, message: "变量集ID不能为空", trigger: "blur" }],
    variableSetVersion: [{ required: true, message: "变量集版本不能为空", trigger: "blur" }],
    yDefId: [{ required: true, message: "Y定义ID不能为空", trigger: "blur" }],
    artifactType: [{ required: true, message: "制品类型不能为空", trigger: "change" }],
    artifactUri: [{ required: true, message: "制品URI不能为空", trigger: "blur" }],
    artifactHash: [{ required: true, message: "制品SHA-256不能为空", trigger: "blur" }],
    engineVersion: [{ required: true, message: "引擎版本不能为空", trigger: "blur" }],
    configJson: [{ required: true, message: "制品内容不能为空", trigger: "blur" }],
    developerId: [{ required: true, message: "开发负责人不能为空", trigger: "blur" }],
    trainingStartTime: [{ required: true, message: "训练开始时间不能为空", trigger: "change" }],
    trainingEndTime: [{ required: true, message: "训练结束时间不能为空", trigger: "change" }],
};
const validationVisible = ref(false);
const validationStatusFields = [
    { key: "ootStatus", label: "OOT状态" },
    { key: "discriminationStatus", label: "区分度状态" },
    { key: "stabilityStatus", label: "稳定性状态" },
    { key: "calibrationStatus", label: "校准状态" },
    { key: "explainabilityStatus", label: "解释性状态" },
    { key: "fairnessStatus", label: "公平性状态" },
] as const;
const createInitialValidation = (): RiskModelValidationForm => ({
    validationNo: "",
    modelVersionId: "",
    validationType: "INDEPENDENT",
    validatorId: "",
    sampleScope: "{}",
    sampleCount: 0,
    ootFlag: "Y",
    metricsJson: '{"auc":null,"ks":null,"psi":null}',
    ootStatus: "PENDING",
    discriminationStatus: "PENDING",
    stabilityStatus: "PENDING",
    calibrationStatus: "PENDING",
    explainabilityStatus: "PENDING",
    fairnessStatus: "PENDING",
    validationStatus: "DRAFT",
    conclusion: "",
});
const validationForm = ref<RiskModelValidationForm>(createInitialValidation());
const approvalVisible = ref(false);
const approvalAction = ref<"DEPLOY" | "RETIRE">("DEPLOY");
const approvalVersion = ref<RiskModelVersionVO>();
const approvalForm = reactive<RiskModelApprovalForm>({
    approverId: "",
    opinion: "",
    artifactContent: "",
});

const getList = async () => {
    await withLoading(async () => {
        const res = await listModel(queryParams.value);
        modelList.value = res.data?.rows || [];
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
const latestValidation = (row: RiskModelVersionVO) =>
    validationMap.value[String(row.modelVersionId)];
const loadVersions = async () => {
    if (!selectedModel.value) return;
    historyLoading.value = true;
    try {
        const res = await getModelVersionHistory(selectedModel.value.modelId);
        versionList.value = res.data || [];
        const histories = await Promise.all(
            versionList.value.map((version) => getModelValidationHistory(version.modelVersionId)),
        );
        const nextMap: Record<string, RiskModelValidationVO> = {};
        histories.forEach((history, index) => {
            const latest = history.data?.[0];
            if (latest) nextMap[String(versionList.value[index].modelVersionId)] = latest;
        });
        validationMap.value = nextMap;
    } finally {
        historyLoading.value = false;
    }
};
const selectModel = async (row: RiskModelVO) => {
    selectedModel.value = row;
    await loadVersions();
};
const handleAdd = () => openModelDialog("登记模型");
const handleEdit = async (row: RiskModelVO) => {
    const res = await getModel(row.modelId);
    modelForm.value = { ...initialModel, ...res.data };
    showModelDialog("编辑模型");
};
const submitModel = async () => {
    await modelFormRef.value?.validate();
    buttonLoading.value = true;
    try {
        if (modelForm.value.modelId) await updateModel(modelForm.value);
        else await addModel(modelForm.value);
        modal.msgSuccess("保存成功");
        closeModelDialog();
        await getList();
    } finally {
        buttonLoading.value = false;
    }
};
const handleAddVersion = (row: RiskModelVO) => {
    openVersionDialog("登记模型版本");
    versionForm.value = {
        ...initialVersion,
        modelId: row.modelId,
        algorithmType: row.algorithmType,
    };
    selectedModel.value = row;
};
const handleEditVersion = (row: RiskModelVersionVO) => {
    const {
        modelVersionId,
        modelId,
        versionNo,
        algorithmType,
        variableSetId,
        variableSetVersion,
        yDefId,
        artifactType,
        artifactUri,
        artifactHash,
        engineVersion,
        configJson,
        developerId,
        trainingScope,
        trainingStartTime,
        trainingEndTime,
        trainingSampleCount,
        remark,
    } = row;
    versionForm.value = {
        modelVersionId,
        modelId,
        versionNo,
        algorithmType,
        variableSetId,
        variableSetVersion,
        yDefId,
        artifactType,
        artifactUri,
        artifactHash,
        engineVersion,
        configJson,
        developerId,
        trainingScope,
        trainingStartTime,
        trainingEndTime,
        trainingSampleCount,
        remark,
    };
    showVersionDialog(`编辑草稿 ${row.versionNo}`);
};
const submitVersion = async () => {
    await versionFormRef.value?.validate();
    try {
        JSON.parse(versionForm.value.configJson);
    } catch {
        modal.msgError("制品内容必须是合法 JSON");
        return;
    }
    buttonLoading.value = true;
    try {
        if (versionForm.value.modelVersionId) await updateModelVersion(versionForm.value);
        else await addModelVersion(versionForm.value);
        modal.msgSuccess("模型版本已保存");
        closeVersionDialog();
        await loadVersions();
    } finally {
        buttonLoading.value = false;
    }
};
const openValidation = (row: RiskModelVersionVO) => {
    const current = latestValidation(row);
    validationForm.value = current
        ? { ...createInitialValidation(), ...current, conclusion: current.conclusion || "" }
        : {
              ...createInitialValidation(),
              validationNo: `VAL-${row.modelVersionId}-${Date.now()}`,
              modelVersionId: row.modelVersionId,
          };
    validationVisible.value = true;
};
const submitValidation = async () => {
    const form = validationForm.value;
    if (!form.validationNo.trim() || !String(form.validatorId).trim() || !form.conclusion.trim()) {
        modal.msgError("验证编号、验证人员和验证结论不能为空");
        return;
    }
    try {
        JSON.parse(form.sampleScope);
        JSON.parse(form.metricsJson);
    } catch {
        modal.msgError("样本范围和完整指标必须是合法 JSON");
        return;
    }
    buttonLoading.value = true;
    try {
        if (form.validationId) await updateModelValidation(form);
        else await addModelValidation(form);
        modal.msgSuccess("验证记录已保存，发布门禁由服务端复核");
        validationVisible.value = false;
        await loadVersions();
    } finally {
        buttonLoading.value = false;
    }
};
const openApproval = (action: "DEPLOY" | "RETIRE", row: RiskModelVersionVO) => {
    const validation = latestValidation(row);
    if (
        action === "DEPLOY" &&
        (!validation ||
            validation.validationStatus !== "PASSED" ||
            validation.independentFlag === "N")
    ) {
        modal.msgError("模型尚无满足独立性要求的通过验证记录，不能批准部署");
        return;
    }
    approvalAction.value = action;
    approvalVersion.value = row;
    Object.assign(approvalForm, { approverId: "", opinion: "", artifactContent: row.configJson });
    approvalVisible.value = true;
};
const submitApproval = async () => {
    if (
        !approvalVersion.value ||
        !String(approvalForm.approverId).trim() ||
        !approvalForm.opinion.trim()
    ) {
        modal.msgError("授权人和意见/原因不能为空");
        return;
    }
    if (approvalAction.value === "DEPLOY" && !approvalForm.artifactContent.trim()) {
        modal.msgError("批准前必须提供待核验的制品原文");
        return;
    }
    const versionId = approvalVersion.value.modelVersionId;
    buttonLoading.value = true;
    try {
        if (approvalAction.value === "DEPLOY") {
            await approveModelVersion(versionId, approvalForm);
            await deployModelVersion(versionId);
            modal.msgSuccess("模型版本已批准并部署");
        } else {
            await retireModelVersion(versionId, {
                operatorId: approvalForm.approverId,
                reason: approvalForm.opinion,
            });
            modal.msgSuccess("模型版本已授权退役");
        }
        approvalVisible.value = false;
        await loadVersions();
        await getList();
    } finally {
        buttonLoading.value = false;
    }
};
const rejectVersion = async (row: RiskModelVersionVO) => {
    const approverId = window.prompt("驳回审批人ID", "") || "";
    const opinion = window.prompt("驳回原因", "独立验证或公平性门禁未通过") || "";
    if (!approverId.trim() || !opinion.trim()) return;
    await rejectModelVersion(row.modelVersionId, { approverId, opinion });
    modal.msgSuccess("模型版本已驳回，历史制品保留");
    await loadVersions();
};
const standbyVersion = async (row: RiskModelVersionVO) => {
    const operatorId = window.prompt("操作人ID", "") || "";
    const reason = window.prompt("备用原因", "保留为备用版本") || "";
    if (!operatorId.trim() || !reason.trim()) return;
    await standbyModelVersion(row.modelVersionId, { operatorId, reason });
    modal.msgSuccess("模型版本已标记备用");
    await loadVersions();
};
onMounted(getList);
</script>

<style scoped>
.code-input :deep(textarea) {
    font-family: Consolas, Monaco, monospace;
}
</style>
