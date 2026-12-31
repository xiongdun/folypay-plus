<template>
    <div class="p-2 page-shell risk-strategy-page">
        <div class="search-wrap">
            <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
                <template #header
                    ><div
                        class="panel-heading search-panel-toggle"
                        @click="showSearch = !showSearch"
                    >
                        <h3>策略筛选</h3>
                    </div></template
                >
                <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
                    <el-form-item label="策略编码" prop="strategyCode"
                        ><el-input
                            v-model="queryParams.strategyCode"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item label="策略名称" prop="strategyName"
                        ><el-input
                            v-model="queryParams.strategyName"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item label="适用场景" prop="sceneCode">
                        <el-select v-model="queryParams.sceneCode" clearable
                            ><el-option
                                v-for="dict in risk_scene"
                                :key="dict.value"
                                :label="dict.label"
                                :value="dict.value"
                        /></el-select>
                    </el-form-item>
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
            <template #header>
                <div class="toolbar-shell">
                    <div class="table-heading"><h3>策略主档</h3></div>
                    <div class="toolbar-actions">
                        <el-button
                            v-hasPermi="['risk:strategy:add']"
                            type="primary"
                            plain
                            icon="Plus"
                            @click="handleAdd"
                            >新增策略</el-button
                        >
                        <right-toolbar
                            v-model:show-search="showSearch"
                            :search="false"
                            @query-table="getList"
                        />
                    </div>
                </div>
            </template>
            <el-table
                v-loading="loading"
                border
                class="data-table"
                :data="strategyList"
                highlight-current-row
                row-key="strategyId"
                @row-click="selectStrategy"
            >
                <el-table-column label="策略编码" prop="strategyCode" min-width="160" />
                <el-table-column label="策略名称" prop="strategyName" min-width="170" />
                <el-table-column label="场景" prop="sceneCode" width="140"
                    ><template #default="scope"
                        ><dict-tag :options="risk_scene" :value="scope.row.sceneCode" /></template
                ></el-table-column>
                <el-table-column label="类型" prop="strategyType" width="110" />
                <el-table-column label="冠军版本" prop="currentVersion" width="100" />
                <el-table-column label="状态" width="100"
                    ><template #default="scope"
                        ><dict-tag
                            :options="risk_strategy_status"
                            :value="scope.row.strategyStatus" /></template
                ></el-table-column>
                <el-table-column
                    label="说明"
                    prop="description"
                    min-width="180"
                    show-overflow-tooltip
                />
                <el-table-column
                    label="操作"
                    width="125"
                    fixed="right"
                    align="center"
                    class-name="small-padding fixed-width"
                >
                    <template #default="scope">
                        <el-tooltip content="编辑" placement="top">
                            <el-button
                                v-hasPermi="['risk:strategy:edit']"
                                link
                                type="primary"
                                icon="Edit"
                                @click.stop="handleEdit(scope.row as RiskStrategyVO)"
                            />
                        </el-tooltip>
                        <el-tooltip content="新版本" placement="top">
                            <el-button
                                v-hasPermi="['risk:strategy:add']"
                                link
                                type="primary"
                                icon="Plus"
                                @click.stop="handleAddVersion(scope.row as RiskStrategyVO)"
                            />
                        </el-tooltip>
                        <el-tooltip content="版本管理" placement="top">
                            <el-button
                                v-hasPermi="['risk:strategy:query']"
                                link
                                type="primary"
                                icon="View"
                                @click.stop="selectStrategy(scope.row as RiskStrategyVO)"
                            />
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

        <el-card v-if="selectedStrategy" shadow="never" class="mt-3">
            <template #header>
                <div class="toolbar-shell">
                    <div>
                        <strong>{{ selectedStrategy.strategyName }}</strong
                        ><span class="ml-2">{{ selectedStrategy.strategyCode }}</span>
                    </div>
                    <el-button
                        v-hasPermi="['risk:strategy:add']"
                        type="primary"
                        plain
                        icon="Plus"
                        @click="handleAddVersion(selectedStrategy)"
                        >创建草稿版本</el-button
                    >
                </div>
            </template>
            <el-tabs v-model="activeTab">
                <el-tab-pane label="版本与发布门禁" name="versions">
                    <el-table v-loading="historyLoading" :data="versionList" border class="data-table">
                        <el-table-column label="版本" prop="versionNo" width="90" />
                        <el-table-column label="状态" width="110"
                            ><template #default="scope"
                                ><dict-tag
                                    :options="risk_version_status"
                                    :value="scope.row.versionStatus" /></template
                        ></el-table-column>
                        <el-table-column label="静态校验" prop="staticCheckStatus" width="100" />
                        <el-table-column
                            label="依赖校验"
                            prop="dependencyCheckStatus"
                            width="100"
                        />
                        <el-table-column label="回归" prop="regressionStatus" width="100" />
                        <el-table-column label="变量集版本" prop="variableSetVersion" width="110" />
                        <el-table-column label="引擎" prop="engineVersion" width="120" />
                        <el-table-column
                            label="制品哈希"
                            prop="artifactHash"
                            min-width="150"
                            show-overflow-tooltip
                        />
                        <el-table-column
                            label="变更说明"
                            prop="changeSummary"
                            min-width="170"
                            show-overflow-tooltip
                        />
                        <el-table-column
                            label="操作"
                            width="250"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <el-tooltip
                                    v-if="scope.row.versionStatus === 'DRAFT'"
                                    content="编辑"
                                    placement="top"
                                >
                                    <el-button
                                        v-hasPermi="['risk:strategy:edit']"
                                        link
                                        type="primary"
                                        icon="Edit"
                                        @click="handleEditVersion(scope.row as RiskStrategyVersionVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="复制草稿" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:add']"
                                        link
                                        type="primary"
                                        icon="CopyDocument"
                                        @click="handleCopyVersion(scope.row as RiskStrategyVersionVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="节点" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:query']"
                                        link
                                        type="primary"
                                        icon="Connection"
                                        @click="handleNodes(scope.row as RiskStrategyVersionVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="校验" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:validate']"
                                        link
                                        type="primary"
                                        icon="Checked"
                                        @click="handleValidate(scope.row as RiskStrategyVersionVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="回归" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:regress']"
                                        link
                                        type="primary"
                                        icon="RefreshLeft"
                                        @click="handleRegression(scope.row as RiskStrategyVersionVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="审批" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:approve']"
                                        link
                                        type="success"
                                        icon="CircleCheck"
                                        @click="openApproval('VERSION', scope.row.strategyVersionId)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="发布/灰度" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:add']"
                                        link
                                        type="warning"
                                        icon="Upload"
                                        @click="openRelease(scope.row as RiskStrategyVersionVO)"
                                    />
                                </el-tooltip>
                            </template>
                        </el-table-column>
                    </el-table>
                </el-tab-pane>
                <el-tab-pane label="发布、灰度与回滚" name="releases">
                    <el-table v-loading="historyLoading" :data="releaseList" border class="data-table">
                        <el-table-column label="发布单号" prop="releaseNo" min-width="150" />
                        <el-table-column label="目标版本ID" prop="strategyVersionId" width="100" />
                        <el-table-column label="模式" width="100"
                            ><template #default="scope"
                                ><dict-tag
                                    :options="risk_release_mode"
                                    :value="scope.row.releaseMode" /></template
                        ></el-table-column>
                        <el-table-column label="流量" width="90"
                            ><template #default="scope"
                                >{{ scope.row.trafficRate ?? "-" }}%</template
                            ></el-table-column
                        >
                        <el-table-column label="渠道/客群" min-width="150"
                            ><template #default="scope"
                                >{{ scope.row.channel || "-" }} /
                                {{ scope.row.customerGroup || "-" }}</template
                            ></el-table-column
                        >
                        <el-table-column label="提交人/审批人数" width="150"
                            ><template #default="scope">{{
                                scope.row.submitter || "-"
                            }} / {{ scope.row.requiredApprovals || 1 }}</template></el-table-column
                        >
                        <el-table-column label="第二审批人" width="130"
                            ><template #default="scope">{{
                                scope.row.secondApprover || "-"
                            }}</template></el-table-column
                        >
                        <el-table-column label="审批" width="110"
                            ><template #default="scope"
                                ><dict-tag
                                    :options="risk_approval_status"
                                    :value="scope.row.approvalStatus" /></template
                        ></el-table-column>
                        <el-table-column label="状态" width="110"
                            ><template #default="scope"
                                ><dict-tag
                                    :options="risk_release_status"
                                    :value="scope.row.releaseStatus" /></template
                        ></el-table-column>
                        <el-table-column label="生效时间" width="165"
                            ><template #default="scope">{{
                                parseTime(scope.row.effectiveTime)
                            }}</template></el-table-column
                        >
                        <el-table-column
                            label="影子差异/护栏"
                            prop="shadowDiffSummary"
                            min-width="160"
                            show-overflow-tooltip
                        />
                        <el-table-column
                            label="操作"
                            width="220"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <el-tooltip content="审批" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:approve']"
                                        link
                                        type="success"
                                        icon="CircleCheck"
                                        @click="openApproval('RELEASE', scope.row.releaseId)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="激活" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:publish']"
                                        link
                                        type="primary"
                                        icon="VideoPlay"
                                        @click="
                                            handleReleaseAction(
                                                'activate',
                                                scope.row as RiskStrategyReleaseVO,
                                            )
                                        "
                                    />
                                </el-tooltip>
                                <el-tooltip content="暂停" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:edit']"
                                        link
                                        type="warning"
                                        icon="VideoPause"
                                        @click="
                                            handleReleaseAction(
                                                'pause',
                                                scope.row as RiskStrategyReleaseVO,
                                            )
                                        "
                                    />
                                </el-tooltip>
                                <el-tooltip content="停止" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:edit']"
                                        link
                                        type="danger"
                                        icon="CircleClose"
                                        @click="
                                            handleReleaseAction(
                                                'stop',
                                                scope.row as RiskStrategyReleaseVO,
                                            )
                                        "
                                    />
                                </el-tooltip>
                                <el-tooltip content="护栏" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:guardrail']"
                                        link
                                        type="primary"
                                        icon="Warning"
                                        @click="openGuardrail(scope.row as RiskStrategyReleaseVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="回滚" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:rollback']"
                                        link
                                        type="danger"
                                        icon="RefreshLeft"
                                        @click="openRollback(scope.row as RiskStrategyReleaseVO)"
                                    />
                                </el-tooltip>
                            </template>
                        </el-table-column>
                    </el-table>
                </el-tab-pane>
                <el-tab-pane label="冠军挑战者实验" name="experiments">
                    <div class="toolbar-shell mb-3">
                        <div class="table-heading"><h3>冠军挑战者实验</h3></div>
                        <div class="toolbar-actions">
                            <el-button
                                v-hasPermi="['risk:operations:experiment', 'risk:strategy:edit', 'risk:strategy:add']"
                                type="primary"
                                plain
                                icon="Plus"
                                @click="openExperimentDialog"
                                >新增实验</el-button
                            >
                            <right-toolbar
                                v-model:show-search="showSearch"
                                :search="false"
                                @query-table="loadExperiments"
                            />
                        </div>
                    </div>
                    <el-table
                        v-loading="experimentLoading"
                        :data="experimentList"
                        border
                        class="data-table"
                    >
                        <el-table-column label="实验编码" prop="experimentCode" min-width="150" />
                        <el-table-column label="名称" prop="experimentName" min-width="160" />
                        <el-table-column label="冠军版本" prop="championVersionId" width="110" />
                        <el-table-column label="挑战者版本" prop="challengerVersionId" width="120" />
                        <el-table-column label="流量(%)" prop="trafficRate" width="90" />
                        <el-table-column label="样本/成熟" width="120"
                            ><template #default="scope">{{
                                `${scope.row.sampleCount || 0}/${scope.row.matureSampleCount || 0}`
                            }}</template></el-table-column
                        >
                        <el-table-column label="状态" prop="experimentStatus" width="130" />
                        <el-table-column
                            label="操作"
                            width="250"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <el-tooltip content="启动" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:operations:experiment', 'risk:strategy:edit', 'risk:strategy:add']"
                                        link
                                        type="success"
                                        icon="VideoPlay"
                                        @click="startExperiment(scope.row as RiskExperimentVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="暂停" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:operations:experiment', 'risk:strategy:edit', 'risk:strategy:add']"
                                        link
                                        type="warning"
                                        icon="VideoPause"
                                        @click="pauseExperiment(scope.row as RiskExperimentVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="记录评价" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:operations:experiment', 'risk:strategy:edit', 'risk:strategy:add']"
                                        link
                                        icon="EditPen"
                                        @click="openEvaluation(scope.row as RiskExperimentVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="晋级申请" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:operations:experiment', 'risk:strategy:edit', 'risk:strategy:add']"
                                        link
                                        type="primary"
                                        icon="Top"
                                        @click="requestExperimentPromotion(scope.row as RiskExperimentVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="晋级审批" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:approve', 'risk:operations:experiment']"
                                        link
                                        type="success"
                                        icon="CircleCheck"
                                        @click="openExperimentApproval(scope.row as RiskExperimentVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="驳回" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:strategy:approve', 'risk:operations:experiment']"
                                        link
                                        type="danger"
                                        icon="CircleClose"
                                        @click="rejectExperimentPromotion(scope.row as RiskExperimentVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="终止" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:operations:experiment', 'risk:strategy:edit', 'risk:strategy:add']"
                                        link
                                        type="danger"
                                        icon="SwitchButton"
                                        @click="terminateExperiment(scope.row as RiskExperimentVO)"
                                    />
                                </el-tooltip>
                            </template>
                        </el-table-column>
                    </el-table>
                </el-tab-pane>
            </el-tabs>
        </el-card>

        <el-dialog
            v-model="strategyDialog.visible"
            :title="strategyDialog.title"
            width="680px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-form
                ref="strategyFormRef"
                :model="strategyForm"
                :rules="strategyRules"
                label-width="110px"
            >
                <el-form-item label="策略编码" prop="strategyCode"
                    ><el-input
                        v-model="strategyForm.strategyCode"
                        :disabled="!!strategyForm.strategyId"
                        maxlength="64"
                /></el-form-item>
                <el-form-item label="策略名称" prop="strategyName"
                    ><el-input v-model="strategyForm.strategyName" maxlength="128"
                /></el-form-item>
                <el-form-item label="适用场景" prop="sceneCode"
                    ><el-select v-model="strategyForm.sceneCode"
                        ><el-option
                            v-for="dict in risk_scene"
                            :key="dict.value"
                            :label="dict.label"
                            :value="dict.value" /></el-select
                ></el-form-item>
                <el-form-item label="策略类型" prop="strategyType"
                    ><el-select v-model="strategyForm.strategyType"
                        ><el-option label="策略 DAG" value="DAG" /><el-option
                            label="决策表"
                            value="DECISION_TABLE" /><el-option
                            label="规则集"
                            value="RULE_SET" /></el-select
                ></el-form-item>
                <el-form-item label="负责人ID" prop="ownerId"
                    ><el-input v-model="strategyForm.ownerId" type="number" :min="1"
                /></el-form-item>
                <el-form-item label="策略说明" prop="description"
                    ><el-input
                        v-model="strategyForm.description"
                        type="textarea"
                        :rows="3"
                        maxlength="1000"
                        show-word-limit
                /></el-form-item>
            </el-form>
            <template #footer
                ><el-button @click="closeStrategyDialog">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitStrategy"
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
            <el-alert
                title="已发布版本不可直接修改；复制草稿会保留历史制品和审批证据。"
                type="info"
                :closable="false"
                class="mb-3"
            />
            <el-form
                ref="versionFormRef"
                :model="versionForm"
                :rules="versionRules"
                label-width="120px"
            >
                <el-row :gutter="16">
                    <el-col :span="12"
                        ><el-form-item label="版本号" prop="versionNo"
                            ><el-input
                                v-model="versionForm.versionNo"
                                placeholder="留空自动递增" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="兼容引擎" prop="engineVersion"
                            ><el-input v-model="versionForm.engineVersion" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="变量集ID" prop="variableSetId"
                            ><el-input
                                v-model="versionForm.variableSetId"
                                type="number"
                                :min="1" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="变量集版本" prop="variableSetVersion"
                            ><el-input v-model="versionForm.variableSetVersion" /></el-form-item
                    ></el-col>
                </el-row>
                <el-card shadow="never" class="mb-3">
                    <template #header>
                        <div class="flex flex-wrap items-center gap-2">
                            <span>策略结构设计</span>
                            <el-select v-model="builderNodeType" style="width: 150px">
                                <el-option label="规则集/分层处置" value="RULE_SET" />
                                <el-option label="决策表矩阵" value="DECISION_TABLE" />
                                <el-option label="决策树" value="DECISION_TREE" />
                                <el-option label="子策略" value="SUB_STRATEGY" />
                                <el-option label="额度" value="LIMIT" />
                                <el-option label="定价" value="PRICING" />
                            </el-select>
                            <el-input
                                v-model="builderNodeId"
                                placeholder="节点编码，如 RULE_2"
                                style="width: 190px"
                            />
                            <el-button type="primary" @click="insertBuilderNode"
                                >插入节点</el-button
                            >
                        </div>
                    </template>
                    <el-descriptions v-if="definitionInsight" :column="3" border size="small">
                        <el-descriptions-item label="节点数">{{
                            definitionInsight.nodeCount
                        }}</el-descriptions-item>
                        <el-descriptions-item label="决策表矩阵">{{
                            definitionInsight.matrixTableCount
                        }}</el-descriptions-item>
                        <el-descriptions-item label="决策树分支">{{
                            definitionInsight.treeBranchCount
                        }}</el-descriptions-item>
                        <el-descriptions-item label="子策略">{{
                            definitionInsight.subStrategies.join("、") || "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="互斥组">{{
                            definitionInsight.mutexGroups.join("、") || "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="分层处置">{{
                            definitionInsight.dispositionCodes.join("、") || "-"
                        }}</el-descriptions-item>
                    </el-descriptions>
                    <div v-if="definitionInsight?.priorities?.length" class="mt-2">
                        <el-tag
                            v-for="item in definitionInsight.priorities"
                            :key="item.nodeCode"
                            class="mr-2"
                            size="small"
                            >{{ item.nodeCode }}：优先级 {{ item.priority ?? "-" }}
                            {{ item.mutexGroup ? `（互斥组 ${item.mutexGroup}）` : "" }}</el-tag
                        >
                    </div>
                    <el-alert
                        v-else-if="definitionTestErrors.length"
                        type="warning"
                        :title="definitionTestErrors.join('；')"
                        :closable="false"
                    />
                </el-card>
                <el-form-item label="DAG 定义" prop="definitionJson"
                    ><el-input
                        v-model="versionForm.definitionJson"
                        type="textarea"
                        :rows="14"
                        spellcheck="false"
                        class="code-input"
                /></el-form-item>
                <el-form-item label="变更说明" prop="changeSummary"
                    ><el-input
                        v-model="versionForm.changeSummary"
                        type="textarea"
                        :rows="2"
                        maxlength="1000"
                        show-word-limit
                /></el-form-item>
            </el-form>
            <template #footer
                ><el-button @click="closeVersionDialog">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitVersion"
                    >校验并保存</el-button
                ></template
            >
        </el-dialog>

        <el-dialog
            v-model="regressionVisible"
            title="历史样本回归"
            width="900px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-form label-width="120px">
                <el-form-item label="允许差异率"
                    ><el-input-number
                        v-model="regressionForm.allowedDifferenceRate"
                        :min="0"
                        :max="1"
                        :step="0.01"
                        :precision="2"
                /></el-form-item>
                <el-form-item label="历史样本 JSON"
                    ><el-input v-model="samplesJson" type="textarea" :rows="10" class="code-input"
                /></el-form-item>
            </el-form>
            <template v-if="regressionReport">
                <el-alert
                    :title="regressionReport.passed ? '回归门禁通过' : '差异超出批准范围，禁止发布'"
                    :type="regressionReport.passed ? 'success' : 'error'"
                    :closable="false"
                    show-icon
                />
                <el-descriptions :column="4" border class="mt-3">
                    <el-descriptions-item label="样本数">{{
                        regressionReport.sampleCount
                    }}</el-descriptions-item
                    ><el-descriptions-item label="差异数">{{
                        regressionReport.differenceCount
                    }}</el-descriptions-item>
                    <el-descriptions-item label="差异率">{{
                        regressionReport.differenceRate
                    }}</el-descriptions-item
                    ><el-descriptions-item label="允许差异率">{{
                        regressionReport.allowedDifferenceRate
                    }}</el-descriptions-item>
                </el-descriptions>
                <el-table :data="regressionReport.differences" border class="mt-3" max-height="240">
                    <el-table-column label="样本" prop="sampleId" width="140" /><el-table-column
                        label="预期节点"
                        min-width="180"
                        ><template #default="scope">{{
                            scope.row.expectedNodeIds?.join(" → ") || "-"
                        }}</template></el-table-column
                    >
                    <el-table-column label="实际节点" min-width="180"
                        ><template #default="scope">{{
                            scope.row.actualNodeIds?.join(" → ") || "-"
                        }}</template></el-table-column
                    ><el-table-column label="说明" prop="description" min-width="180" />
                </el-table>
            </template>
            <template #footer
                ><el-button @click="regressionVisible = false">关闭</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitRegression"
                    >执行回归</el-button
                ></template
            >
        </el-dialog>

        <el-dialog
            v-model="approvalVisible"
            title="独立审批"
            width="520px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-alert
                title="审批必须由具备独立权限的人员完成；服务端会复核全部发布门禁。"
                type="warning"
                :closable="false"
                class="mb-3"
            />
            <el-form label-width="90px"
                ><el-form-item label="审批人" required
                    ><el-input
                        v-model="approvalForm.approver"
                        placeholder="请输入授权审批人" /></el-form-item
                ><el-form-item label="审批意见"
                    ><el-input
                        v-model="approvalForm.opinion"
                        type="textarea"
                        :rows="4"
                        maxlength="500"
                        show-word-limit /></el-form-item
            ></el-form>
            <template #footer
                ><el-button @click="approvalVisible = false">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitApproval"
                    >批准</el-button
                ></template
            >
        </el-dialog>

        <el-dialog
            v-model="releaseVisible"
            title="创建发布/灰度申请"
            width="720px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-form :model="releaseForm" label-width="120px">
                <el-row :gutter="16">
                    <el-col :span="12"
                        ><el-form-item label="提交人" required
                            ><el-input
                                v-model="releaseForm.submitter"
                                placeholder="不能作为审批人" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="审批人数"
                            ><el-select v-model="releaseForm.requiredApprovals"
                                ><el-option label="单审" :value="1" /><el-option
                                    label="双人审批"
                                    :value="2" /></el-select></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="运行模式" required
                            ><el-select v-model="releaseForm.releaseMode"
                                ><el-option label="在线" value="ONLINE" /><el-option
                                    label="影子"
                                    value="SHADOW" /><el-option
                                    label="灰度"
                                    value="GRAY" /></el-select></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="流量比例(%)"
                            ><el-input-number
                                v-model="releaseForm.trafficRate"
                                :min="0"
                                :max="100"
                                :precision="2" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="产品ID"
                            ><el-input
                                v-model="releaseForm.productId"
                                type="number"
                                :min="1" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="渠道"
                            ><el-input v-model="releaseForm.channel" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="客群"
                            ><el-input v-model="releaseForm.customerGroup" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="观察期(天)"
                            ><el-input-number
                                v-model="releaseForm.observationDays"
                                :min="1" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="生效时间"
                            ><el-date-picker
                                v-model="releaseForm.effectiveTime"
                                type="datetime"
                                value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="失效时间"
                            ><el-date-picker
                                v-model="releaseForm.expireTime"
                                type="datetime"
                                value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item
                    ></el-col>
                </el-row>
                <el-form-item label="路由规则 JSON"
                    ><el-input
                        v-model="releaseForm.routeRuleJson"
                        type="textarea"
                        :rows="3"
                        class="code-input"
                /></el-form-item>
                <el-form-item label="护栏 JSON"
                    ><el-input
                        v-model="releaseForm.guardrailJson"
                        type="textarea"
                        :rows="4"
                        class="code-input"
                /></el-form-item>
            </el-form>
            <template #footer
                ><el-button @click="releaseVisible = false">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitRelease"
                    >提交发布申请</el-button
                ></template
            >
        </el-dialog>

        <el-dialog v-model="rollbackVisible" title="新增记录式回滚" width="560px" append-to-body>
            <el-alert
                title="回滚不会修改或删除历史版本，将创建一条指向目标有效版本的新发布记录。"
                type="warning"
                :closable="false"
                class="mb-3"
            />
            <el-form label-width="110px"
                ><el-form-item label="目标版本" required
                    ><el-select v-model="rollbackForm.targetVersionId"
                        ><el-option
                            v-for="version in versionList"
                            :key="version.strategyVersionId"
                            :label="version.versionNo"
                            :value="version.strategyVersionId" /></el-select></el-form-item
                ><el-form-item label="生效时间"
                    ><el-date-picker
                        v-model="rollbackForm.effectiveTime"
                        type="datetime"
                        value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item
                ><el-form-item label="回滚原因"
                    ><el-input
                        v-model="rollbackForm.reason"
                        type="textarea"
                        :rows="3"
                        maxlength="500" /></el-form-item
            ></el-form>
            <template #footer
                ><el-button @click="rollbackVisible = false">取消</el-button
                ><el-button type="danger" :loading="buttonLoading" @click="submitRollback"
                    >创建回滚记录</el-button
                ></template
            >
        </el-dialog>

        <el-dialog v-model="guardrailVisible" title="灰度护栏评估" width="620px" append-to-body>
            <el-form label-width="140px"
                ><el-form-item label="样本数"
                    ><el-input-number
                        v-model="guardrailMetrics.sampleCount"
                        :min="0" /></el-form-item
                ><el-form-item label="通过率(0-1)"
                    ><el-input-number
                        v-model="guardrailMetrics.passRate"
                        :min="0"
                        :max="1"
                        :step="0.01"
                        :precision="4" /></el-form-item
                ><el-form-item label="错误率(0-1)"
                    ><el-input-number
                        v-model="guardrailMetrics.errorRate"
                        :min="0"
                        :max="1"
                        :step="0.01"
                        :precision="4" /></el-form-item
                ><el-form-item label="全量 P99(ms)"
                    ><el-input-number
                        v-model="guardrailMetrics.p99LatencyMillis"
                        :min="0" /></el-form-item
            ></el-form>
            <el-alert
                v-if="guardrailResult"
                :title="guardrailResult.passed ? '护栏通过' : '护栏越界，发布已暂停继续放量'"
                :type="guardrailResult.passed ? 'success' : 'error'"
                :description="guardrailResult.violations?.join('；')"
                :closable="false"
            />
            <template #footer
                ><el-button @click="guardrailVisible = false">关闭</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitGuardrail"
                    >执行评估</el-button
                ></template
            >
        </el-dialog>

        <el-dialog v-model="experimentVisible" title="新增策略实验" width="720px" append-to-body>
            <el-form :model="experimentForm" label-width="120px">
                <el-row :gutter="16">
                    <el-col :span="12"
                        ><el-form-item label="实验编码" required
                            ><el-input v-model="experimentForm.experimentCode" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="实验名称" required
                            ><el-input v-model="experimentForm.experimentName" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="场景" required
                            ><el-input v-model="experimentForm.sceneCode" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="流量(%)"
                            ><el-input-number
                                v-model="experimentForm.trafficRate"
                                :min="0"
                                :max="100" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="冠军版本" required
                            ><el-select v-model="experimentForm.championVersionId"
                                ><el-option
                                    v-for="version in versionList"
                                    :key="version.strategyVersionId"
                                    :label="version.versionNo"
                                    :value="version.strategyVersionId" /></el-select
                        ></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="挑战者版本" required
                            ><el-select v-model="experimentForm.challengerVersionId"
                                ><el-option
                                    v-for="version in versionList"
                                    :key="version.strategyVersionId"
                                    :label="version.versionNo"
                                    :value="version.strategyVersionId" /></el-select
                        ></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="开始时间" required
                            ><el-date-picker
                                v-model="experimentForm.startTime"
                                type="datetime"
                                value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item
                    ></el-col>
                    <el-col :span="12"
                        ><el-form-item label="观察期(天)" required
                            ><el-input-number
                                v-model="experimentForm.observationDays"
                                :min="1" /></el-form-item
                    ></el-col>
                </el-row>
                <el-form-item label="晋级条件 JSON" required
                    ><el-input
                        v-model="experimentForm.metricDefinitionJson"
                        type="textarea"
                        :rows="3"
                        class="code-input"
                /></el-form-item>
                <el-form-item label="护栏 JSON"
                    ><el-input
                        v-model="experimentForm.guardrailJson"
                        type="textarea"
                        :rows="3"
                        class="code-input"
                /></el-form-item>
            </el-form>
            <template #footer
                ><el-button @click="experimentVisible = false">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitExperiment"
                    >保存实验</el-button
                ></template
            >
        </el-dialog>

        <el-dialog v-model="evaluationVisible" title="记录成熟样本评价" width="520px" append-to-body>
            <el-form label-width="120px">
                <el-form-item label="样本数"
                    ><el-input-number v-model="evaluationForm.sampleCount" :min="0"
                /></el-form-item>
                <el-form-item label="成熟样本数"
                    ><el-input-number v-model="evaluationForm.matureSampleCount" :min="0"
                /></el-form-item>
            </el-form>
            <el-alert
                v-if="experimentEvaluation"
                :title="
                    String(
                        (experimentEvaluation as Record<string, unknown>).passed === true
                            ? '实验评价满足晋级条件'
                            : '实验评价未满足晋级条件',
                    )
                "
                :type="
                    (experimentEvaluation as Record<string, unknown>).passed === true
                        ? 'success'
                        : 'warning'
                "
                :description="
                    Array.isArray((experimentEvaluation as Record<string, unknown>).reasons)
                        ? ((experimentEvaluation as Record<string, unknown>).reasons as string[]).join(
                              '；',
                          )
                        : ''
                "
                :closable="false"
            />
            <template #footer
                ><el-button @click="evaluationVisible = false">关闭</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitEvaluation"
                    >提交评价</el-button
                ></template
            >
        </el-dialog>

        <el-dialog
            v-model="experimentApprovalVisible"
            title="挑战者晋级审批"
            width="520px"
            append-to-body
        >
            <el-form label-width="110px">
                <el-form-item label="实验"
                    ><el-input :model-value="experimentApprovalTarget?.experimentName" disabled
                /></el-form-item>
                <el-form-item label="审批人" required
                    ><el-input v-model="experimentApprovalForm.approver"
                /></el-form-item>
                <el-form-item label="审批意见"
                    ><el-input
                        v-model="experimentApprovalForm.opinion"
                        type="textarea"
                        :rows="3"
                /></el-form-item>
            </el-form>
            <template #footer
                ><el-button @click="experimentApprovalVisible = false">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitExperimentApproval"
                    >批准晋级</el-button
                ></template
            >
        </el-dialog>

        <el-drawer v-model="nodesVisible" title="版本节点快照" size="75%">
            <el-table :data="nodeList" border
                ><el-table-column label="顺序" prop="nodeSeq" width="70" /><el-table-column
                    label="节点编码"
                    prop="nodeCode"
                    min-width="150" /><el-table-column
                    label="名称"
                    prop="nodeName"
                    min-width="140" /><el-table-column
                    label="类型"
                    prop="nodeType"
                    width="120" /><el-table-column
                    label="上游"
                    prop="upstreamCodes"
                    min-width="150" /><el-table-column
                    label="结构化配置"
                    prop="configJson"
                    min-width="250"
                    show-overflow-tooltip /><el-table-column
                    label="制品哈希"
                    prop="ruleArtifactHash"
                    min-width="180"
                    show-overflow-tooltip
            /></el-table>
        </el-drawer>
    </div>
</template>

<script setup name="RiskStrategy" lang="ts">
import {
    activateStrategyRelease,
    addStrategy,
    addStrategyRelease,
    addStrategyVersion,
    approveStrategyRelease,
    approveStrategyVersion,
    copyStrategyVersion,
    evaluateStrategyGuardrail,
    getStrategy,
    listStrategyExperiment,
    addStrategyExperiment,
    startStrategyExperiment,
    pauseStrategyExperiment,
    terminateStrategyExperiment,
    recordStrategyExperimentEvaluation,
    requestStrategyExperimentPromotion,
    approveStrategyExperimentPromotion,
    rejectStrategyExperimentPromotion,
    getStrategyReleaseHistory,
    getStrategyVersionHistory,
    getStrategyVersionNodes,
    listStrategy,
    pauseStrategyRelease,
    regressStrategyVersion,
    rollbackStrategyRelease,
    stopStrategyRelease,
    updateStrategy,
    updateStrategyVersion,
    validateStrategyVersion,
} from "@/api/risk/strategy";
import type {
    RiskId,
    RiskStrategyApprovalForm,
    RiskStrategyForm,
    RiskStrategyNodeVO,
    RiskStrategyQuery,
    RiskExperimentForm,
    RiskExperimentQuery,
    RiskExperimentVO,
    RiskStrategyReleaseForm,
    RiskStrategyReleaseVO,
    RiskStrategyRollbackForm,
    RiskStrategyVO,
    RiskStrategyVersionForm,
    RiskStrategyVersionVO,
    StrategyGuardrailMetrics,
    StrategyGuardrailResult,
    StrategyRegressionReport,
} from "@/api/risk/strategy/types";
import { useLoading } from "@/hooks/async/useLoading";
import { useFormDialog } from "@/hooks/dialog/useFormDialog";
import { useSearchReset } from "@/hooks/form/useSearchReset";
import { useSearchToggle } from "@/hooks/form/useSearchToggle";
import modal from "@/plugins/modal";
import { useDict } from "@/utils/dict";
import { parseTime } from "@/utils/ruoyi";
import {
    appendStrategyNode,
    inspectStrategyDefinition,
    parseRegressionSamples,
    validateReleaseApprovalForm,
    validateReleaseForm,
    validateStrategyDefinition,
} from "@/views/risk/riskBusiness";

const {
    risk_scene,
    risk_strategy_status,
    risk_version_status,
    risk_release_status,
    risk_approval_status,
    risk_release_mode,
} = toRefs<any>(
    useDict(
        "risk_scene",
        "risk_strategy_status",
        "risk_version_status",
        "risk_release_status",
        "risk_approval_status",
        "risk_release_mode",
    ),
);
const queryFormRef = ref<ElFormInstance>();
const strategyFormRef = ref<ElFormInstance>();
const versionFormRef = ref<ElFormInstance>();
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const strategyList = ref<RiskStrategyVO[]>([]);
const versionList = ref<RiskStrategyVersionVO[]>([]);
const releaseList = ref<RiskStrategyReleaseVO[]>([]);
const nodeList = ref<RiskStrategyNodeVO[]>([]);
const selectedStrategy = ref<RiskStrategyVO>();
const total = ref(0);
const activeTab = ref("versions");
const historyLoading = ref(false);
const buttonLoading = ref(false);
const queryParams = ref<RiskStrategyQuery>({ pageNum: 1, pageSize: 10 });

const initialStrategy: RiskStrategyForm = {
    strategyCode: "",
    strategyName: "",
    sceneCode: "",
    strategyType: "DAG",
    description: "",
};
const strategyForm = ref<RiskStrategyForm>({ ...initialStrategy });
const {
    dialog: strategyDialog,
    openDialog: openStrategyDialog,
    showDialog: showStrategyDialog,
    closeDialog: closeStrategyDialog,
} = useFormDialog({
    form: strategyForm,
    formRef: strategyFormRef,
    initialFormData: initialStrategy,
});
const initialVersion: RiskStrategyVersionForm = {
    strategyId: "",
    versionNo: "",
    engineVersion: "engine-1.0",
    definitionJson: JSON.stringify(
        {
            nodes: [
                {
                    nodeCode: "start",
                    nodeName: "准入",
                    nodeType: "RULE_SET",
                    upstreamCodes: [],
                    configJson: {},
                },
            ],
        },
        null,
        2,
    ),
    changeSummary: "",
};
const versionForm = ref<RiskStrategyVersionForm>({ ...initialVersion });
const {
    dialog: versionDialog,
    openDialog: openVersionDialog,
    showDialog: showVersionDialog,
    closeDialog: closeVersionDialog,
} = useFormDialog({ form: versionForm, formRef: versionFormRef, initialFormData: initialVersion });
const strategyRules = {
    strategyCode: [{ required: true, message: "策略编码不能为空", trigger: "blur" }],
    strategyName: [{ required: true, message: "策略名称不能为空", trigger: "blur" }],
    sceneCode: [{ required: true, message: "适用场景不能为空", trigger: "change" }],
    strategyType: [{ required: true, message: "策略类型不能为空", trigger: "change" }],
};
const versionRules = {
    definitionJson: [{ required: true, message: "策略定义不能为空", trigger: "blur" }],
};

const regressionVisible = ref(false);
const regressionVersionId = ref<RiskId>("");
const regressionForm = reactive({ allowedDifferenceRate: 0.1 });
const samplesJson = ref(
    JSON.stringify(
        [
            {
                sampleId: "history-001",
                variables: { apply_count_30d: 0 },
                expectedNodeIds: ["start"],
            },
        ],
        null,
        2,
    ),
);
const regressionReport = ref<StrategyRegressionReport>();
const approvalVisible = ref(false);
const approvalTarget = ref<{ type: "VERSION" | "RELEASE"; id: RiskId }>();
const approvalForm = reactive<RiskStrategyApprovalForm>({ approver: "", opinion: "" });
const releaseVisible = ref(false);
const releaseForm = ref<RiskStrategyReleaseForm>({
    strategyId: "",
    strategyVersionId: "",
    sceneCode: "",
    submitter: "",
    requiredApprovals: 2,
    releaseMode: "SHADOW",
    trafficRate: 0,
    guardrailJson: '{"minPassRate":0,"maxErrorRate":0.01,"maxLatencyMillis":2000}',
    observationDays: 7,
});
const rollbackVisible = ref(false);
const rollbackReleaseId = ref<RiskId>("");
const rollbackForm = ref<RiskStrategyRollbackForm>({ targetVersionId: "", reason: "" });
const nodesVisible = ref(false);
const guardrailVisible = ref(false);
const guardrailReleaseId = ref<RiskId>("");
const guardrailMetrics = reactive<StrategyGuardrailMetrics>({
    sampleCount: 0,
    passRate: 1,
    errorRate: 0,
    p99LatencyMillis: 0,
});
const guardrailResult = ref<StrategyGuardrailResult>();
const builderNodeType = ref<
    "RULE_SET" | "DECISION_TABLE" | "DECISION_TREE" | "SUB_STRATEGY" | "LIMIT" | "PRICING"
>("RULE_SET");
const builderNodeId = ref("RULE_1");
const definitionInsight = ref<ReturnType<typeof inspectStrategyDefinition>["insight"]>();
const definitionTestErrors = ref<string[]>([]);
const experimentList = ref<RiskExperimentVO[]>([]);
const experimentLoading = ref(false);
const experimentVisible = ref(false);
const evaluationVisible = ref(false);
const experimentApprovalVisible = ref(false);
const experimentEvaluation = ref<Record<string, unknown>>();
const experimentApprovalTarget = ref<RiskExperimentVO>();
const experimentApprovalForm = reactive<RiskStrategyApprovalForm>({ approver: "", opinion: "" });
const experimentForm = ref<RiskExperimentForm>({
    experimentCode: "",
    experimentName: "",
    sceneCode: "",
    championId: "",
    championVersionId: "",
    challengerId: "",
    challengerVersionId: "",
    trafficRate: 10,
    startTime: "",
    observationDays: 7,
    metricDefinitionJson: '{"minMatureSamples":100,"badRateImprovementMin":0}',
    guardrailJson: '{"maxErrorRate":0.01}',
});
const evaluationForm = reactive({ sampleCount: 0, matureSampleCount: 0 });

const getList = async () => {
    await withLoading(async () => {
        const res = await listStrategy(queryParams.value);
        strategyList.value = res.data?.rows || [];
        total.value = res.data?.total || 0;
        if (selectedStrategy.value) {
            const refreshed = strategyList.value.find(
                (item) => item.strategyId === selectedStrategy.value?.strategyId,
            );
            if (refreshed) selectedStrategy.value = refreshed;
        }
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

const loadHistory = async () => {
    if (!selectedStrategy.value) return;
    historyLoading.value = true;
    try {
        const [versions, releases] = await Promise.all([
            getStrategyVersionHistory(selectedStrategy.value.strategyId),
            getStrategyReleaseHistory(selectedStrategy.value.strategyId),
        ]);
        versionList.value = versions.data || [];
        releaseList.value = releases.data || [];
        await loadExperiments();
    } finally {
        historyLoading.value = false;
    }
};
const loadExperiments = async () => {
    if (!selectedStrategy.value) {
        experimentList.value = [];
        return;
    }
    experimentLoading.value = true;
    try {
        const query: RiskExperimentQuery = {
            pageNum: 1,
            pageSize: 50,
            championId: selectedStrategy.value.strategyId,
        };
        const res = await listStrategyExperiment(query);
        experimentList.value = res.data?.rows || [];
    } finally {
        experimentLoading.value = false;
    }
};
const refreshDefinitionInsight = () => {
    const result = inspectStrategyDefinition(versionForm.value.definitionJson || "");
    definitionInsight.value = result.insight;
    definitionTestErrors.value = result.errors;
};
const insertBuilderNode = () => {
    const result = appendStrategyNode(
        versionForm.value.definitionJson,
        builderNodeType.value,
        builderNodeId.value,
    );
    if (result.error) {
        modal.msgError(result.error);
        return;
    }
    versionForm.value.definitionJson = result.definitionJson || "";
    refreshDefinitionInsight();
    modal.msgSuccess(`已插入 ${builderNodeType.value} 节点 ${builderNodeId.value}`);
};
const openExperimentDialog = () => {
    if (!selectedStrategy.value) {
        modal.msgError("请先选择策略");
        return;
    }
    experimentForm.value = {
        experimentCode: "",
        experimentName: "",
        sceneCode: selectedStrategy.value.sceneCode || "",
        championId: selectedStrategy.value.strategyId,
        championVersionId: "",
        challengerId: selectedStrategy.value.strategyId,
        challengerVersionId: "",
        trafficRate: 10,
        startTime: "",
        observationDays: 7,
        metricDefinitionJson: '{"minMatureSamples":100,"badRateImprovementMin":0}',
        guardrailJson: '{"maxErrorRate":0.01}',
    };
    experimentVisible.value = true;
};
const submitExperiment = async () => {
    if (
        !experimentForm.value.experimentCode.trim() ||
        !experimentForm.value.experimentName.trim() ||
        !experimentForm.value.championVersionId ||
        !experimentForm.value.challengerVersionId ||
        !experimentForm.value.startTime
    ) {
        modal.msgError("实验编码、名称、冠军/挑战者版本与开始时间不能为空");
        return;
    }
    if (
        String(experimentForm.value.championVersionId) ===
        String(experimentForm.value.challengerVersionId)
    ) {
        modal.msgError("冠军与挑战者版本不能相同");
        return;
    }
    buttonLoading.value = true;
    try {
        await addStrategyExperiment(experimentForm.value);
        modal.msgSuccess("实验草稿已创建");
        experimentVisible.value = false;
        await loadExperiments();
    } finally {
        buttonLoading.value = false;
    }
};
const startExperiment = async (row: RiskExperimentVO) => {
    await modal.confirm(`确认启动实验 ${row.experimentCode}？`);
    await startStrategyExperiment(row.experimentId);
    modal.msgSuccess("实验已启动");
    await loadExperiments();
};
const pauseExperiment = async (row: RiskExperimentVO) => {
    await modal.confirm(`确认暂停实验 ${row.experimentCode} 的挑战者流量？`);
    await pauseStrategyExperiment(row.experimentId);
    modal.msgSuccess("实验已暂停");
    await loadExperiments();
};
const terminateExperiment = async (row: RiskExperimentVO) => {
    await modal.confirm(`确认终止实验 ${row.experimentCode}？后续流量将回落冠军。`);
    await terminateStrategyExperiment(row.experimentId, {
        operator: approvalForm.approver || "operator",
        reason: "运营手动终止",
    });
    modal.msgSuccess("实验已终止");
    await loadExperiments();
};
const openEvaluation = (row: RiskExperimentVO) => {
    experimentApprovalTarget.value = row;
    evaluationForm.sampleCount = row.sampleCount || 0;
    evaluationForm.matureSampleCount = row.matureSampleCount || 0;
    experimentEvaluation.value = undefined;
    evaluationVisible.value = true;
};
const submitEvaluation = async () => {
    if (!experimentApprovalTarget.value) return;
    buttonLoading.value = true;
    try {
        const res = await recordStrategyExperimentEvaluation(experimentApprovalTarget.value.experimentId, {
            ...evaluationForm,
        });
        experimentEvaluation.value = res.data as Record<string, unknown>;
        await loadExperiments();
    } finally {
        buttonLoading.value = false;
    }
};
const requestExperimentPromotion = async (row: RiskExperimentVO) => {
    await modal.confirm(`确认对实验 ${row.experimentCode} 发起挑战者晋级申请？`);
    await requestStrategyExperimentPromotion(row.experimentId);
    modal.msgSuccess("晋级申请已生成，等待独立审批");
    await loadExperiments();
};
const openExperimentApproval = (row: RiskExperimentVO) => {
    experimentApprovalTarget.value = row;
    experimentApprovalForm.approver = "";
    experimentApprovalForm.opinion = "";
    experimentApprovalVisible.value = true;
};
const submitExperimentApproval = async () => {
    if (!experimentApprovalTarget.value) return;
    if (!experimentApprovalForm.approver.trim()) {
        modal.msgError("审批人不能为空");
        return;
    }
    buttonLoading.value = true;
    try {
        await approveStrategyExperimentPromotion(
            experimentApprovalTarget.value.experimentId,
            experimentApprovalForm,
        );
        modal.msgSuccess("挑战者晋级已批准");
        experimentApprovalVisible.value = false;
        await loadExperiments();
        await loadHistory();
    } finally {
        buttonLoading.value = false;
    }
};
const rejectExperimentPromotion = async (row: RiskExperimentVO) => {
    await modal.confirm(`确认驳回实验 ${row.experimentCode} 的挑战者晋级申请？`);
    await rejectStrategyExperimentPromotion(row.experimentId, {
        approver: experimentApprovalForm.approver || "approver",
        opinion: "晋级条件或人工评审未通过",
    });
    modal.msgSuccess("已驳回晋级申请");
    await loadExperiments();
};
const selectStrategy = async (row: RiskStrategyVO) => {
    selectedStrategy.value = row;
    await loadHistory();
};
const handleAdd = () => openStrategyDialog("新增策略");
const handleEdit = async (row: RiskStrategyVO) => {
    const res = await getStrategy(row.strategyId);
    strategyForm.value = { ...initialStrategy, ...res.data };
    showStrategyDialog("编辑策略");
};
const submitStrategy = async () => {
    await strategyFormRef.value?.validate();
    buttonLoading.value = true;
    try {
        if (strategyForm.value.strategyId) await updateStrategy(strategyForm.value);
        else await addStrategy(strategyForm.value);
        modal.msgSuccess("保存成功");
        closeStrategyDialog();
        await getList();
    } finally {
        buttonLoading.value = false;
    }
};

const handleAddVersion = (strategy: RiskStrategyVO) => {
    selectedStrategy.value = strategy;
    openVersionDialog("创建策略草稿");
    versionForm.value = { ...initialVersion, strategyId: strategy.strategyId };
};
const handleEditVersion = (row: RiskStrategyVersionVO) => {
    versionForm.value = {
        strategyVersionId: row.strategyVersionId,
        strategyId: row.strategyId,
        versionNo: row.versionNo,
        definitionJson: row.definitionJson,
        engineVersion: row.engineVersion,
        variableSetId: row.variableSetId,
        variableSetVersion: row.variableSetVersion,
        changeSummary: row.changeSummary,
        remark: row.remark,
    };
    refreshDefinitionInsight();
    showVersionDialog(`编辑草稿 ${row.versionNo}`);
};
const handleCopyVersion = async (row: RiskStrategyVersionVO) => {
    const res = await copyStrategyVersion(
        row.strategyVersionId,
        `复制 ${row.versionNo} 创建新草稿`,
    );
    if (res.data) handleEditVersion(res.data);
    await loadHistory();
};
const submitVersion = async () => {
    await versionFormRef.value?.validate();
    refreshDefinitionInsight();
    const errors = validateStrategyDefinition(versionForm.value.definitionJson);
    if (errors.length) {
        modal.msgError(errors.join("；"));
        return;
    }
    buttonLoading.value = true;
    try {
        if (versionForm.value.strategyVersionId) await updateStrategyVersion(versionForm.value);
        else await addStrategyVersion(versionForm.value);
        modal.msgSuccess("草稿已保存，请继续执行服务端校验和回归");
        closeVersionDialog();
        await loadHistory();
    } finally {
        buttonLoading.value = false;
    }
};
const handleNodes = async (row: RiskStrategyVersionVO) => {
    const res = await getStrategyVersionNodes(row.strategyVersionId);
    nodeList.value = res.data || [];
    nodesVisible.value = true;
};
const handleValidate = async (row: RiskStrategyVersionVO) => {
    const res = await validateStrategyVersion(row.strategyVersionId);
    const passed =
        res.data?.staticCheckStatus === "PASSED" && res.data?.dependencyCheckStatus === "PASSED";
    passed
        ? modal.msgSuccess("静态与依赖校验通过")
        : modal.msgWarning("校验未完全通过，请查看版本状态");
    await loadHistory();
};
const handleRegression = (row: RiskStrategyVersionVO) => {
    regressionVersionId.value = row.strategyVersionId;
    regressionReport.value = undefined;
    regressionVisible.value = true;
};
const submitRegression = async () => {
    const parsed = parseRegressionSamples(samplesJson.value);
    if (parsed.error) {
        modal.msgError(parsed.error);
        return;
    }
    buttonLoading.value = true;
    try {
        const res = await regressStrategyVersion(regressionVersionId.value, {
            samples: parsed.samples,
            allowedDifferenceRate: regressionForm.allowedDifferenceRate,
        });
        regressionReport.value = res.data;
        await loadHistory();
    } finally {
        buttonLoading.value = false;
    }
};

const openApproval = (type: "VERSION" | "RELEASE", id: RiskId) => {
    approvalTarget.value = { type, id };
    approvalForm.approver = "";
    approvalForm.opinion = "";
    approvalVisible.value = true;
};
const submitApproval = async () => {
    if (!approvalTarget.value || !approvalForm.approver.trim()) {
        modal.msgError("审批人不能为空");
        return;
    }
    buttonLoading.value = true;
    try {
        if (approvalTarget.value.type === "VERSION")
            await approveStrategyVersion(approvalTarget.value.id, approvalForm);
        else await approveStrategyRelease(approvalTarget.value.id, approvalForm);
        modal.msgSuccess("审批完成");
        approvalVisible.value = false;
        await loadHistory();
    } finally {
        buttonLoading.value = false;
    }
};
const openRelease = (row: RiskStrategyVersionVO) => {
    if (!selectedStrategy.value) return;
    if (row.versionStatus !== "APPROVED" && row.versionStatus !== "PUBLISHED") {
        modal.msgError("仅审批通过且完成发布门禁的版本可以创建发布或灰度申请");
        return;
    }
    releaseForm.value = {
        strategyId: row.strategyId,
        strategyVersionId: row.strategyVersionId,
        sceneCode: selectedStrategy.value.sceneCode,
        submitter: "",
        requiredApprovals: 2,
        releaseMode: "SHADOW",
        trafficRate: 0,
        guardrailJson: '{"minPassRate":0,"maxErrorRate":0.01,"maxLatencyMillis":2000}',
        observationDays: 7,
    };
    releaseVisible.value = true;
};
const submitRelease = async () => {
    const errors = validateReleaseApprovalForm(releaseForm.value);
    if (errors.length) {
        modal.msgError(errors.join("；"));
        return;
    }
    buttonLoading.value = true;
    try {
        await addStrategyRelease(releaseForm.value);
        modal.msgSuccess("发布申请已创建，等待独立审批");
        releaseVisible.value = false;
        activeTab.value = "releases";
        await loadHistory();
    } finally {
        buttonLoading.value = false;
    }
};
const handleReleaseAction = async (
    action: "activate" | "pause" | "stop",
    row: RiskStrategyReleaseVO,
) => {
    await modal.confirm(
        `确认对发布单 ${row.releaseNo} 执行${action === "activate" ? "激活" : action === "pause" ? "暂停放量" : "停止"}？`,
    );
    if (action === "activate") await activateStrategyRelease(row.releaseId);
    else if (action === "pause") await pauseStrategyRelease(row.releaseId);
    else await stopStrategyRelease(row.releaseId);
    modal.msgSuccess("操作完成");
    await loadHistory();
    await getList();
};
const openRollback = (row: RiskStrategyReleaseVO) => {
    rollbackReleaseId.value = row.releaseId;
    rollbackForm.value = { targetVersionId: "", reason: "" };
    rollbackVisible.value = true;
};
const submitRollback = async () => {
    if (!rollbackForm.value.targetVersionId || !rollbackForm.value.reason?.trim()) {
        modal.msgError("目标版本和回滚原因不能为空");
        return;
    }
    buttonLoading.value = true;
    try {
        await rollbackStrategyRelease(rollbackReleaseId.value, rollbackForm.value);
        modal.msgSuccess("回滚发布记录已创建，需审批后生效");
        rollbackVisible.value = false;
        await loadHistory();
    } finally {
        buttonLoading.value = false;
    }
};
const openGuardrail = (row: RiskStrategyReleaseVO) => {
    guardrailReleaseId.value = row.releaseId;
    guardrailResult.value = undefined;
    guardrailVisible.value = true;
};
const submitGuardrail = async () => {
    buttonLoading.value = true;
    try {
        const res = await evaluateStrategyGuardrail(guardrailReleaseId.value, guardrailMetrics);
        guardrailResult.value = res.data;
        await loadHistory();
    } finally {
        buttonLoading.value = false;
    }
};

watch(
    () => versionForm.value.definitionJson,
    () => {
        if (versionDialog.visible) refreshDefinitionInsight();
    },
);
onMounted(async () => {
    await getList();
    refreshDefinitionInsight();
});
</script>

<style scoped>
.code-input :deep(textarea) {
    font-family: Consolas, Monaco, monospace;
}
</style>
