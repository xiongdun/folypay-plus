<template>
  <div class="p-2 page-shell credit-product-risk-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form inline class="query-form">
          <el-form-item label="产品ID">
            <el-input v-model="query.productId" placeholder="产品ID" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item>
            <el-button v-hasPermi="['credit:product-risk:list']" type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </div>
    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading"><h3>产品风险配置版本</h3></div>
          <div class="toolbar-actions">
            <el-button v-hasPermi="['credit:product-risk:add']" type="primary" plain icon="Plus" @click="openCreate">新增配置版本</el-button>
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="load" />
          </div>
        </div>
      </template>
      <el-alert
        title="风险配置按版本生效：新版本仅作用于新申请，关闭自动生效不影响已有合同；利率、额度、期限、首付与月供收入比在保存与审批时校验。"
        type="info"
        :closable="false"
        class="mb-3"
      />
      <el-table v-loading="loading" :data="list" border class="data-table">
        <el-table-column label="版本" prop="versionNo" width="80" />
        <el-table-column label="产品ID" prop="productId" width="100" />
        <el-table-column label="状态" prop="configStatus" width="120" />
        <el-table-column label="利率区间(%)" width="170">
          <template #default="{ row }">{{ row.minInterestRate ?? '-' }} ~ {{ row.maxInterestRate ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="额度区间" width="180">
          <template #default="{ row }">{{ row.minAmount ?? '-' }} ~ {{ row.maxAmount ?? '-' }}（试放 {{ row.trialMinAmount ?? '-' }}）</template>
        </el-table-column>
        <el-table-column label="期限档位" prop="termOptionsJson" min-width="160" show-overflow-tooltip />
        <el-table-column label="首付/DTI上限" width="150">
          <template #default="{ row }">{{ row.minDownPaymentRate ?? '-' }} / {{ row.maxDtiRate ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="自动生效" prop="autoEffectiveFlag" width="100" />
        <el-table-column label="生效时间" prop="effectiveTime" width="170" />
        <el-table-column label="变更摘要" prop="changeSummary" min-width="180" show-overflow-tooltip />
        <el-table-column label="操作" width="195" fixed="right" align="center">
          <template #default="{ row }">
            <el-tooltip content="编辑草稿" placement="top">
              <el-button v-hasPermi="['credit:product-risk:edit']" link type="primary" icon="Edit" @click="openEdit(row as CreditProductRiskConfigVO)"></el-button>
            </el-tooltip>
            <el-tooltip v-if="row.configStatus === 'DRAFT' || row.configStatus === 'REJECTED'" content="提交审批" placement="top">
              <el-button v-hasPermi="['credit:product-risk:edit']" link type="warning" icon="Upload" @click="submitRow(row as CreditProductRiskConfigVO)"></el-button>
            </el-tooltip>
            <el-tooltip v-if="row.configStatus === 'PENDING_APPROVAL'" content="审批通过" placement="top">
              <el-button v-hasPermi="['credit:product-risk:approve']" link type="success" icon="CircleCheck" @click="approveRow(row as CreditProductRiskConfigVO)"></el-button>
            </el-tooltip>
            <el-tooltip v-if="row.configStatus === 'PENDING_APPROVAL'" content="拒绝" placement="top">
              <el-button v-hasPermi="['credit:product-risk:approve']" link type="danger" icon="CircleClose" @click="rejectRow(row as CreditProductRiskConfigVO)"></el-button>
            </el-tooltip>
            <el-tooltip v-if="row.configStatus === 'ACTIVE'" content="回滚" placement="top">
              <el-button v-hasPermi="['credit:product-risk:edit', 'credit:product-risk:activate']" link type="warning" icon="RefreshLeft" @click="rollbackRow(row as CreditProductRiskConfigVO)"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="form.riskConfigId ? '编辑产品风险配置' : '新增产品风险配置'" width="760px" append-to-body>
      <el-form :model="form" label-width="130px">
        <el-row :gutter="16">
          <el-col :span="12"><el-form-item label="产品ID" required><el-input v-model="form.productId" type="number" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="基础利率(%)"><el-input-number v-model="form.baseRate" :precision="4" :step="0.01" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最低利率(%)"><el-input-number v-model="form.minInterestRate" :precision="4" :step="0.01" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最高利率(%)"><el-input-number v-model="form.maxInterestRate" :precision="4" :step="0.01" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="风险溢价上限"><el-input-number v-model="form.riskPremiumCap" :precision="4" :step="0.01" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="CAT口径版本"><el-input v-model="form.catCalcVersion" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最低额度"><el-input-number v-model="form.minAmount" :min="0" :precision="2" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最高额度"><el-input-number v-model="form.maxAmount" :min="0" :precision="2" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="试放最低额度"><el-input-number v-model="form.trialMinAmount" :min="0" :precision="2" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="首付下限"><el-input-number v-model="form.minDownPaymentRate" :min="0" :max="1" :precision="4" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="月供收入比上限"><el-input-number v-model="form.maxDtiRate" :min="0" :max="1" :precision="4" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="自动生效"><el-select v-model="form.autoEffectiveFlag"><el-option label="否" value="N" /><el-option label="是" value="Y" /></el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="生效时间"><el-date-picker v-model="form.effectiveTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="失效时间"><el-date-picker v-model="form.expireTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col>
        </el-row>
        <el-form-item label="等级利率档位 JSON"><el-input v-model="form.riskGradeRatesJson" type="textarea" :rows="3" class="code-input" /></el-form-item>
        <el-form-item label="期限档位 JSON"><el-input v-model="form.termOptionsJson" type="textarea" :rows="3" class="code-input" /></el-form-item>
        <el-form-item label="变更摘要"><el-input v-model="form.changeSummary" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button v-hasPermi="['credit:product-risk:edit']" type="primary" :loading="acting" @click="save">保存草稿</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import modal from '@/plugins/modal';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import {
  approveCreditProductRiskConfig,
  createCreditProductRiskConfig,
  listCreditProductRiskConfig,
  rejectCreditProductRiskConfig,
  rollbackCreditProductRiskConfig,
  submitCreditProductRiskConfig,
  updateCreditProductRiskConfig
} from '@/api/credit/product-risk';
import type { CreditProductRiskConfigForm, CreditProductRiskConfigVO } from '@/api/credit/product-risk/types';

const { showSearch } = useSearchToggle();
const loading = ref(false);
const acting = ref(false);
const query = ref<{ productId?: string }>({ productId: '' });
const list = ref<CreditProductRiskConfigVO[]>([]);
const dialogVisible = ref(false);
const form = ref<CreditProductRiskConfigForm>({
  productId: '', baseRate: 0, minInterestRate: 0, maxInterestRate: 60, riskPremiumCap: 20,
  catCalcVersion: 'CAT_V1', minAmount: 0, maxAmount: 50000, trialMinAmount: 1000,
  riskGradeRatesJson: '{}', termOptionsJson: '[3,6,12]', minDownPaymentRate: 0, maxDtiRate: 0.6,
  autoEffectiveFlag: 'N', changeSummary: ''
});

function validateJsonObject(text: string | undefined, field: string): boolean {
  if (!text) return true;
  try {
    const parsed = JSON.parse(text);
    if (parsed === null || typeof parsed !== 'object') {
      modal.msgError(`${field}必须是 JSON 对象或数组`);
      return false;
    }
    return true;
  } catch {
    modal.msgError(`${field}必须是合法 JSON`);
    return false;
  }
}

async function load() {
  loading.value = true;
  try {
    list.value = (await listCreditProductRiskConfig(query.value.productId ? { productId: query.value.productId } : undefined)).data || [];
  } finally {
    loading.value = false;
  }
}

function handleQuery() {
  void load();
}

function resetQuery() {
  query.value.productId = '';
  void load();
}

function openCreate() {
  form.value = {
    productId: '', baseRate: 0, minInterestRate: 0, maxInterestRate: 60, riskPremiumCap: 20,
    catCalcVersion: 'CAT_V1', minAmount: 0, maxAmount: 50000, trialMinAmount: 1000,
    riskGradeRatesJson: '{}', termOptionsJson: '[3,6,12]', minDownPaymentRate: 0, maxDtiRate: 0.6,
    autoEffectiveFlag: 'N', changeSummary: ''
  };
  dialogVisible.value = true;
}

function openEdit(row: CreditProductRiskConfigVO) {
  form.value = { ...row, productId: row.productId };
  dialogVisible.value = true;
}

async function save() {
  if (!form.value.productId) {
    modal.msgError('产品ID不能为空');
    return;
  }
  if (!validateJsonObject(form.value.riskGradeRatesJson, '等级利率档位') || !validateJsonObject(form.value.termOptionsJson, '期限档位')) return;
  if (form.value.minInterestRate !== undefined && form.value.maxInterestRate !== undefined && form.value.minInterestRate > form.value.maxInterestRate) {
    modal.msgError('最低利率不能高于最高利率');
    return;
  }
  acting.value = true;
  try {
    if (form.value.riskConfigId) await updateCreditProductRiskConfig(form.value);
    else await createCreditProductRiskConfig(form.value);
    modal.msgSuccess('产品风险配置草稿已保存');
    dialogVisible.value = false;
    await load();
  } finally {
    acting.value = false;
  }
}

async function submitRow(row: CreditProductRiskConfigVO) {
  await modal.confirm(`确认提交版本 V${row.versionNo} 审批？`);
  await submitCreditProductRiskConfig(row.riskConfigId);
  modal.msgSuccess('已提交审批');
  await load();
}

async function approveRow(row: CreditProductRiskConfigVO) {
  await modal.confirm(`确认审批通过版本 V${row.versionNo}？`);
  await approveCreditProductRiskConfig(row.riskConfigId, { approvalOpinion: '区间与额度期限校验通过' });
  modal.msgSuccess('配置已审批');
  await load();
}

async function rejectRow(row: CreditProductRiskConfigVO) {
  const opinion = window.prompt('拒绝原因', '配置参数不符合风控要求') || '';
  if (!opinion.trim()) return;
  await rejectCreditProductRiskConfig(row.riskConfigId, { approvalOpinion: opinion });
  modal.msgSuccess('配置已拒绝');
  await load();
}

async function rollbackRow(row: CreditProductRiskConfigVO) {
  const reason = window.prompt('回滚原因', '配置回滚至上一稳定版本') || '';
  if (!reason.trim()) return;
  await rollbackCreditProductRiskConfig(row.riskConfigId, { approvalOpinion: reason });
  modal.msgSuccess('配置已回滚');
  await load();
}

onMounted(load);
</script>
