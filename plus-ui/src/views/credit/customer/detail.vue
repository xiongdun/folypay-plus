<template>
  <div v-loading="loading" class="p-2 page-shell credit-customer-detail">
    <el-page-header title="返回客户列表" @back="goBack">
      <template #content>客户申请快照 #{{ route.params.snapshotId }}</template>
    </el-page-header>
    <template v-if="detail">
      <el-card shadow="hover" class="summary-card">
        <div class="summary-head">
          <div>
            <h3>{{ detail.snapshot.customerName || '客户' }} <credit-status-tag :value="detail.snapshot.bizStatus" /></h3>
            <p>快照ID {{ detail.snapshot.id }} · 申请ID {{ detail.snapshot.applyId }} · 自然人主档 {{ detail.snapshot.customerId }}</p>
          </div>
          <el-button v-hasPermi="['credit:customer:sensitive']" type="warning" :loading="sensitiveLoading" @click="openSensitive">查看敏感详情</el-button>
        </div>
        <el-alert type="info" :closable="false" title="自然人主档跨申请复用；当前区块均为本次申请时点快照，不用最新资料覆盖历史。" />
        <el-descriptions :column="2" border class="detail-descriptions">
          <el-descriptions-item label="CURP">{{ detail.snapshot.curp || '-' }}</el-descriptions-item>
          <el-descriptions-item label="RFC">{{ detail.snapshot.rfc || '-' }}</el-descriptions-item>
          <el-descriptions-item label="INE">{{ detail.snapshot.ine || '-' }}</el-descriptions-item>
          <el-descriptions-item label="手机">{{ detail.snapshot.mobile || '-' }}</el-descriptions-item>
          <el-descriptions-item label="邮箱">{{ detail.snapshot.email || '-' }}</el-descriptions-item>
          <el-descriptions-item label="CLABE">{{ detail.snapshot.clabe || detail.banks[0]?.clabe || '-' }}</el-descriptions-item>
          <el-descriptions-item label="KYC等级">{{ detail.snapshot.kycLevel || '-' }}</el-descriptions-item>
          <el-descriptions-item label="自然人主档证件">{{ detail.master?.documentNumber || '-' }}</el-descriptions-item>
        </el-descriptions>
      </el-card>

      <credit-detail-section title="地址与工作" :empty="!detail.addresses.length && !detail.employments.length">
        <el-descriptions v-for="(item, index) in detail.addresses" :key="`addr-${index}`" :title="`地址 ${index + 1}`" :column="3" border>
          <el-descriptions-item label="州">{{ item.state || '-' }}</el-descriptions-item>
          <el-descriptions-item label="市">{{ item.municipality || '-' }}</el-descriptions-item>
          <el-descriptions-item label="社区">{{ item.colonia || '-' }}</el-descriptions-item>
          <el-descriptions-item label="街道">{{ item.street || '-' }}</el-descriptions-item>
          <el-descriptions-item label="邮编">{{ item.postalCode || '-' }}</el-descriptions-item>
        </el-descriptions>
        <el-descriptions v-for="(item, index) in detail.employments" :key="`work-${index}`" :title="`工作 ${index + 1}`" :column="3" border>
          <el-descriptions-item label="职业">{{ item.occupation || item.position || '-' }}</el-descriptions-item>
          <el-descriptions-item label="单位">{{ item.companyName || item.employerName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="月收入">{{ creditAmount(effectiveMonthlyIncome(item)) }}</el-descriptions-item>
        </el-descriptions>
      </credit-detail-section>

      <credit-detail-section title="银行账户" :empty="!detail.banks.length">
        <el-table :data="detail.banks" border size="small">
          <el-table-column label="银行" min-width="140"><template #default="{ row }">{{ row.bankName || row.bankCode || '-' }}</template></el-table-column>
          <el-table-column label="账号" prop="clabe" min-width="180" />
          <el-table-column label="户名" prop="customerName" min-width="140" />
        </el-table>
      </credit-detail-section>

      <credit-detail-section title="联系人、担保人与授权" :empty="!detail.contacts.length && !detail.guarantors.length && !detail.consents.length">
        <h4 class="sub-title">联系人</h4>
        <el-table :data="detail.contacts" border size="small"><el-table-column label="姓名" prop="customerName" /><el-table-column label="关系" prop="relationship" /><el-table-column label="角色" prop="contactRole" /><el-table-column label="手机" prop="mobile" /></el-table>
        <h4 class="sub-title">担保人</h4>
        <el-table :data="detail.guarantors" border size="small"><el-table-column label="姓名" prop="guarantorCustomerName" /><el-table-column label="角色" prop="guarantorRole" /><el-table-column label="授权状态" prop="consentStatus" /></el-table>
        <h4 class="sub-title">授权</h4>
        <el-table :data="detail.consents" border size="small"><el-table-column label="类型" prop="consentType" /><el-table-column label="方式" prop="consentMethod" /><el-table-column label="授权时间" prop="consentTime" /><el-table-column label="撤回时间" prop="revokedTime" /></el-table>
      </credit-detail-section>

      <credit-detail-section title="验证与其他摘要" :empty="!detail.verifications.length && !detail.finances.length && !detail.buros.length && !detail.documents.length">
        <el-table :data="detail.verifications" border size="small">
          <el-table-column label="验证类型" prop="checkType" /><el-table-column label="结果" prop="result" /><el-table-column label="评分" prop="score" /><el-table-column label="来源" prop="source" /><el-table-column label="验证时间" prop="checkedTime" />
        </el-table>
        <p class="muted">财务 {{ detail.finances.length }} 项 · 征信 {{ detail.buros.length }} 项 · 材料 {{ detail.documents.length }} 项 · 设备 {{ detail.devices.length }} 项</p>
      </credit-detail-section>
    </template>

    <el-dialog v-model="sensitiveVisible" title="客户敏感详情（已记录访问审计）" width="860px">
      <template v-if="sensitive">
        <el-alert type="warning" :closable="false" title="以下为原始敏感字段/影像地址，仅授权用户可见。" />
        <el-descriptions :column="2" border class="detail-descriptions">
          <el-descriptions-item label="CURP">{{ sensitive.snapshot.curp || '-' }}</el-descriptions-item>
          <el-descriptions-item label="RFC">{{ sensitive.snapshot.rfc || '-' }}</el-descriptions-item>
          <el-descriptions-item label="INE">{{ sensitive.snapshot.ine || '-' }}</el-descriptions-item>
          <el-descriptions-item label="手机">{{ sensitive.snapshot.mobile || '-' }}</el-descriptions-item>
          <el-descriptions-item label="CLABE">{{ sensitive.snapshot.clabe || '-' }}</el-descriptions-item>
          <el-descriptions-item label="INE正面"><a v-if="sensitive.snapshot.ineFrontUrl" :href="sensitive.snapshot.ineFrontUrl" target="_blank">查看影像</a><span v-else>-</span></el-descriptions-item>
          <el-descriptions-item label="INE背面"><a v-if="sensitive.snapshot.ineBackUrl" :href="sensitive.snapshot.ineBackUrl" target="_blank">查看影像</a><span v-else>-</span></el-descriptions-item>
          <el-descriptions-item label="自拍"><a v-if="sensitive.snapshot.selfieUrl" :href="sensitive.snapshot.selfieUrl" target="_blank">查看影像</a><span v-else>-</span></el-descriptions-item>
        </el-descriptions>
        <el-table :data="sensitive.verifications" border size="small" class="detail-descriptions">
          <el-table-column label="验证类型" prop="checkType" /><el-table-column label="原始响应" prop="rawResponse" min-width="240" show-overflow-tooltip />
        </el-table>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import modal from '@/plugins/modal';
import { getCreditCustomer, getCreditCustomerSensitive } from '@/api/credit/customer';
import type { CreditCustomerDetailVO, CreditCustomerSensitiveVO } from '@/api/credit/customer/types';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import CreditDetailSection from '@/views/credit/shared/components/CreditDetailSection.vue';
import { creditAmount } from '@/views/credit/shared/creditBusiness';

const route = useRoute();
const router = useRouter();
const loading = ref(true);
const detail = ref<CreditCustomerDetailVO>();
const sensitiveVisible = ref(false);
const sensitiveLoading = ref(false);
const sensitive = ref<CreditCustomerSensitiveVO>();

async function load() {
  loading.value = true;
  try {
    detail.value = (await getCreditCustomer(String(route.params.snapshotId))).data;
  } catch {
    modal.msgError('客户详情加载失败');
  } finally {
    loading.value = false;
  }
}

async function openSensitive() {
  sensitiveLoading.value = true;
  try {
    sensitive.value = (await getCreditCustomerSensitive(String(route.params.snapshotId))).data;
    sensitiveVisible.value = true;
  } catch {
    modal.msgError('敏感详情获取失败');
  } finally {
    sensitiveLoading.value = false;
  }
}

function goBack() {
  void router.push('/credit/customer');
}
function effectiveMonthlyIncome(item: Record<string, any>): number {
  const employmentIncome = Number(item.monthlyIncome || 0);
  if (employmentIncome > 0) return employmentIncome;
  return (detail.value?.finances || [])
    .filter(finance => finance.financeType === 'INCOME')
    .reduce((total, finance) => total + Number(finance.amount || 0), 0);
}
onMounted(load);
</script>

<style scoped>
.summary-card { margin: 12px 0; }
.summary-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; }
.summary-head h3 { margin: 0 0 6px; }
.summary-head p { margin: 0 0 12px; color: var(--el-text-color-secondary); }
.detail-descriptions { margin-top: 12px; }
.sub-title { margin: 12px 0 6px; }
.muted { color: var(--el-text-color-secondary); }
</style>
