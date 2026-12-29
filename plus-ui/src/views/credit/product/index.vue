<template>
  <div class="p-2 page-shell credit-product-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="产品编码" prop="productCode">
            <el-input v-model="queryParams.productCode" clearable placeholder="精确编码" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="产品名称" prop="productName">
            <el-input v-model="queryParams.productName" clearable placeholder="产品名称" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="产品类型" prop="productType">
            <el-select v-model="queryParams.productType" clearable placeholder="全部">
              <el-option v-for="item in credit_product_type" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="产品状态" prop="bizStatus">
            <el-select v-model="queryParams.bizStatus" clearable placeholder="全部">
              <el-option v-for="item in credit_product_status" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="创建时间">
            <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始" end-placeholder="结束" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </div>

    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading"><h3>信贷产品</h3></div>
          <div class="toolbar-actions">
            <el-button v-hasPermi="['credit:product:add']" type="primary" plain icon="Plus" @click="handleAdd">新增产品</el-button>
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList" />
          </div>
        </div>
      </template>
      <el-table v-loading="loading" :data="list" border class="data-table" empty-text="暂无产品">
        <el-table-column label="编码" prop="productCode" min-width="120" />
        <el-table-column label="产品名称" prop="productName" min-width="160" show-overflow-tooltip />
        <el-table-column label="类型" min-width="100">
          <template #default="{ row }"><dict-tag :options="credit_product_type" :value="row.productType" /></template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template>
        </el-table-column>
        <el-table-column label="额度区间" min-width="170">
          <template #default="{ row }">{{ creditAmount(row.minAmount) }} ~ {{ creditAmount(row.maxAmount, row.currency) }}</template>
        </el-table-column>
        <el-table-column label="期限" width="100">
          <template #default="{ row }">{{ row.minTerm ?? '-' }} ~ {{ row.maxTerm ?? '-' }} 期</template>
        </el-table-column>
        <el-table-column label="年利率 / CAT / IVA" min-width="190">
          <template #default="{ row }">{{ creditPercent(row.interestRate) }} / {{ creditPercent(row.catRate) }} / {{ creditPercent(row.taxRate) }}</template>
        </el-table-column>
        <el-table-column label="还款方式 / 渠道" min-width="180">
          <template #default="{ row }">{{ creditStatusLabel(row.repayMethod) }} / {{ row.supportChannels || '-' }}</template>
        </el-table-column>
        <el-table-column label="版本读取时间" width="180">
          <template #default="{ row }">{{ parseTime(row.rowVersion) || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="175" fixed="right" align="center">
          <template #default="{ row }">
            <el-tooltip content="查看/编辑" placement="top">
              <el-button v-hasPermi="['credit:product:query']" link type="primary" icon="Edit" @click="handleEdit(row as CreditProductVO)"></el-button>
            </el-tooltip>
            <el-tooltip v-if="row.bizStatus === 'DRAFT' || row.bizStatus === 'OFF_SHELF'" content="上架" placement="top">
              <el-button
                v-hasPermi="['credit:product:edit']"
                link
                type="success"
                icon="Upload"
                @click="handleLifecycle(row as CreditProductVO, 'on-shelf')"
              ></el-button>
            </el-tooltip>
            <el-tooltip v-if="row.bizStatus === 'ON_SHELF'" content="下架" placement="top">
              <el-button
                v-hasPermi="['credit:product:edit']"
                link
                type="warning"
                icon="Download"
                @click="handleLifecycle(row as CreditProductVO, 'off-shelf')"
              ></el-button>
            </el-tooltip>
            <el-tooltip v-if="row.bizStatus === 'DRAFT' || row.bizStatus === 'OFF_SHELF'" content="归档" placement="top">
              <el-button
                v-hasPermi="['credit:product:archive']"
                link
                type="danger"
                icon="Delete"
                @click="handleLifecycle(row as CreditProductVO, 'archive')"
              ></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
      <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />
    </el-card>

    <el-dialog v-model="dialogVisible" :title="form.productId ? '产品详情/编辑' : '新增产品'" width="860px" destroy-on-close>
      <el-form ref="productFormRef" :model="form" label-width="150px">
        <el-row :gutter="16">
          <el-col :span="12"><el-form-item label="产品编码" prop="productCode" required><el-input v-model="form.productCode" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="产品名称" prop="productName" required><el-input v-model="form.productName" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="西班牙语名称"><el-input v-model="form.productNameEs" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="产品类型" prop="productType" required>
              <el-select v-model="form.productType" style="width: 100%">
                <el-option v-for="item in credit_product_type" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12"><el-form-item label="币种"><el-input v-model="form.currency" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="额度模式"><el-input v-model="form.creditMode" placeholder="REVOLVING / SINGLE" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最小额度"><el-input-number v-model="form.minAmount" :min="0" :precision="2" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最大额度"><el-input-number v-model="form.maxAmount" :min="0" :precision="2" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最小期限（期）"><el-input-number v-model="form.minTerm" :min="1" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最大期限（期）"><el-input-number v-model="form.maxTerm" :min="1" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="年利率（小数）" required><el-input-number v-model="form.interestRate" :min="0" :precision="6" :step="0.01" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="CAT（小数）"><el-input-number v-model="form.catRate" :min="0" :precision="6" :step="0.01" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="逾期罚息利率"><el-input-number v-model="form.overdueRate" :min="0" :precision="6" :step="0.01" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="IVA 税率"><el-input-number v-model="form.taxRate" :min="0" :precision="6" :step="0.01" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="手续费率"><el-input-number v-model="form.feeRate" :min="0" :precision="6" :step="0.01" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="滞纳金"><el-input-number v-model="form.lateFee" :min="0" :precision="2" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="还款方式">
              <el-select v-model="form.repayMethod" clearable style="width: 100%">
                <el-option v-for="item in repay_method" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12"><el-form-item label="支持渠道"><el-input v-model="form.supportChannels" placeholder="SPEI,OXXO,CARD" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="宽限期（天）"><el-input-number v-model="form.graceDays" :min="0" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="风险通过后自动生效"><el-select v-model="form.riskAutoGrant" style="width: 100%"><el-option label="否" value="N" /><el-option label="是" value="Y" /></el-select></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item></el-col>
        </el-row>
        <el-alert v-if="form.bizStatus" type="info" :closable="false" :title="`当前状态：${creditStatusLabel(form.bizStatus)}；状态只能通过上架/下架/归档专用命令变更。`" />
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button v-hasPermi="[form.productId ? 'credit:product:edit' : 'credit:product:add']" type="primary" :loading="saving" @click="submitProduct">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, toRefs } from 'vue';
import { ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useDict } from '@/utils/dict';
import { parseTime } from '@/utils/ruoyi';
import {
  addCreditProduct,
  archiveCreditProduct,
  getCreditProduct,
  listCreditProduct,
  offShelfCreditProduct,
  onShelfCreditProduct,
  updateCreditProduct
} from '@/api/credit/product';
import type { CreditProductForm, CreditProductQuery, CreditProductVO } from '@/api/credit/product/types';
import {
  creditAmount,
  creditPercent,
  creditStatusLabel
} from '@/views/credit/shared/creditBusiness';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import { useCreditList } from '@/views/credit/shared/useCreditList';
import { IdempotentRequestIds } from '@/views/credit/payment/paymentBusiness';

const { showSearch } = useSearchToggle();
const { credit_product_type, credit_product_status, repay_method } = toRefs<any>(
  useDict('credit_product_type', 'credit_product_status', 'repay_method')
);
const requestIds = new IdempotentRequestIds();
const dialogVisible = ref(false);
const saving = ref(false);
const productFormRef = ref<ElFormInstance>();
const emptyForm = (): CreditProductForm => ({
  productCode: '', productName: '', productNameEs: '', productType: 'CASH', currency: 'MXN',
  creditMode: 'REVOLVING', minAmount: undefined, maxAmount: undefined, minTerm: 1, maxTerm: 12,
  termUnit: 'MONTH', interestRate: 0, catRate: undefined, overdueRate: undefined, taxRate: undefined,
  feeRate: undefined, lateFee: undefined, repayMethod: '', supportChannels: '', graceDays: 0,
  riskAutoGrant: 'N', remark: '', expectedVersion: ''
});
const form = reactive<CreditProductForm>(emptyForm());

const { queryParams, queryFormRef, list, total, loading, dateRange, getList, handleQuery, resetQuery } =
  useCreditList<CreditProductQuery & Record<string, any>, CreditProductVO>({
    initialQuery: { pageNum: 1, pageSize: 10, productCode: '', productName: '', productType: '', bizStatus: '', params: {} },
    fetchList: query => listCreditProduct(query as any)
  });

function resetForm() {
  Object.assign(form, emptyForm());
  productFormRef.value?.clearValidate();
}

function handleAdd() {
  resetForm();
  dialogVisible.value = true;
}

async function handleEdit(row: CreditProductVO) {
  resetForm();
  const response = await getCreditProduct(row.productId);
  const detail = response.data || row;
  Object.assign(form, detail, { expectedVersion: detail.rowVersion || row.rowVersion });
  dialogVisible.value = true;
}

async function submitProduct() {
  if (saving.value) return;
  if (!form.productCode.trim() || !form.productName.trim() || !form.productType || form.interestRate === undefined) {
    modal.msgWarning('请至少填写产品编码、名称、类型和年利率');
    return;
  }
  saving.value = true;
  try {
    if (form.productId) {
      await updateCreditProduct({ ...form, expectedVersion: form.expectedVersion || undefined });
    } else {
      await addCreditProduct(form);
    }
    modal.msgSuccess('产品已保存');
    dialogVisible.value = false;
    await getList();
    if (form.productId) {
      await getCreditProduct(form.productId);
    }
  } catch {
    modal.msgError('保存失败，请按服务端校验修正后重试');
  } finally {
    saving.value = false;
  }
}

async function handleLifecycle(row: CreditProductVO, action: 'on-shelf' | 'off-shelf' | 'archive') {
  if (!row.rowVersion) {
    modal.msgWarning('缺少读取版本，请刷新列表后重试');
    return;
  }
  const label = action === 'on-shelf' ? '上架' : action === 'off-shelf' ? '下架' : '归档';
  try {
    const result = await ElMessageBox.prompt(`请输入产品${label}原因（必填）`, `产品${label}`, {
      inputValidator: value => (value && value.trim() ? true : '原因不能为空')
    });
    const scope = `product:${row.productId}:${action}`;
    const requestId = requestIds.get(scope, 'credit-product');
    const command = { requestId, expectedVersion: row.rowVersion, reason: result.value.trim() };
    if (action === 'on-shelf') await onShelfCreditProduct(row.productId, command);
    else if (action === 'off-shelf') await offShelfCreditProduct(row.productId, command);
    else await archiveCreditProduct(row.productId, command);
    requestIds.clear(scope);
    modal.msgSuccess(`已${label}，正在回查最新状态`);
    await getCreditProduct(row.productId);
    await getList();
  } catch (error: any) {
    if (error === 'cancel' || error === 'close') return;
    if (!error?.response) modal.msgError(`${label}失败，可使用同一请求号重试或刷新`);
  }
}

onMounted(getList);
</script>
