<template>
  <div class="p-2 page-shell credit-collection-page">
    <el-card shadow="hover" class="search-panel">
      <el-form ref="queryFormRef" :model="queryParams" :inline="true">
        <el-form-item label="借据号"><el-input v-model="queryParams.billNo" clearable @keyup.enter="handleQuery" /></el-form-item>
        <el-form-item label="负责人"><el-input v-model="queryParams.ownerId" clearable @keyup.enter="handleQuery" /></el-form-item>
        <el-form-item label="案件状态"><el-select v-model="queryParams.caseStatus" clearable placeholder="全部"><el-option label="未领取" value="UNASSIGNED" /><el-option v-for="item in credit_collection_case_status" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
        <el-form-item label="排序"><el-select v-model="queryParams.sortField" clearable placeholder="逾期日最早"><el-option label="逾期金额" value="overdueAmount" /><el-option label="下次跟进" value="nextFollowTime" /><el-option label="承诺还款" value="promiseDate" /></el-select></el-form-item>
        <el-form-item><el-button type="primary" @click="handleQuery">搜索</el-button><el-button @click="resetQuery">重置</el-button></el-form-item>
      </el-form>
    </el-card>
    <el-card shadow="hover" class="table-panel">
      <template #header><div class="toolbar-shell"><h3>逾期催收工作队列</h3><el-button :loading="loading" @click="getList">刷新</el-button></div></template>
      <el-alert type="info" :closable="false" title="队列按逾期计划聚合；人工登记不代表短信/WhatsApp 已发送。系统不展示供应商发送成功回执。" />
      <el-table v-loading="loading" :data="list" border empty-text="暂无逾期借据">
        <el-table-column label="借据号" prop="billNo" min-width="170" /><el-table-column label="借据ID" prop="loanContractId" width="85" /><el-table-column label="客户ID" prop="customerId" width="85" />
        <el-table-column label="逾期期数" prop="overdueScheduleCount" width="90" />
        <el-table-column label="逾期金额" min-width="135"><template #default="{ row }">{{ creditAmount(row.overdueAmount, row.currency) }}</template></el-table-column>
        <el-table-column label="最长逾期天数" prop="maxOverdueDays" width="115" /><el-table-column label="最早应还" prop="earliestDueDate" width="170" />
        <el-table-column label="承诺还款" prop="latestPromiseDate" width="170" /><el-table-column label="下次跟进" prop="nextFollowTime" width="170" />
        <el-table-column label="负责人 / 状态" min-width="170"><template #default="{ row }"><credit-status-tag :value="row.caseStatus || 'OPEN'" /> {{ row.ownerName || row.ownerId || '未领取' }}</template></el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button v-hasPermi="['credit:collection:query']" link type="primary" @click="openDetail(row as CreditCollectionQueueItemVO)">详情/跟进</el-button>
            <el-button v-if="!row.ownerId" v-hasPermi="['credit:collection:claim']" link type="success" :loading="actingId === row.loanContractId" @click="claim(row as CreditCollectionQueueItemVO)">领取</el-button>
            <el-button v-hasPermi="['credit:collection:assign']" link type="warning" @click="assign(row as CreditCollectionQueueItemVO)">分派</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, toRefs } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import { useDict } from '@/utils/dict';
import { assignCreditCollection, claimCreditCollection, listCreditCollectionQueue } from '@/api/credit/collection';
import type { CreditCollectionQueueItemVO, CreditCollectionQueueQuery } from '@/api/credit/collection/types';
import { creditAmount } from '@/views/credit/shared/creditBusiness';
import { useCreditList } from '@/views/credit/shared/useCreditList';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import { IdempotentRequestIds } from '@/views/credit/payment/paymentBusiness';

const router = useRouter();
const { credit_collection_case_status } = toRefs<any>(useDict('credit_collection_case_status'));
const requestIds = new IdempotentRequestIds();
const actingId = ref<string | number>();
const { queryParams, queryFormRef, list, total, loading, getList, handleQuery, resetQuery } =
  useCreditList<CreditCollectionQueueQuery & Record<string, any>, CreditCollectionQueueItemVO>({
    initialQuery: { pageNum: 1, pageSize: 10, billNo: '', ownerId: '', caseStatus: '', sortField: '' },
    fetchList: query => listCreditCollectionQueue(query)
  });

function openDetail(row: CreditCollectionQueueItemVO) {
  void router.push({ name: 'CreditCollectionDetail', params: { loanContractId: String(row.loanContractId) } });
}

async function claim(row: CreditCollectionQueueItemVO) {
  if (actingId.value) return;
  actingId.value = row.loanContractId;
  const scope = `claim:${row.loanContractId}`;
  try {
    await claimCreditCollection(row.loanContractId, { requestId: requestIds.get(scope, 'credit-collection') });
    requestIds.clear(scope);
    modal.msgSuccess('领取结果以最新负责人为准');
    await getList();
  } catch {
    modal.msgError('领取失败：案件可能已被其他催收人员领取，请刷新查看最新归属');
  } finally {
    actingId.value = undefined;
  }
}

async function assign(row: CreditCollectionQueueItemVO) {
  try {
    const owner = await ElMessageBox.prompt(`请输入 ${row.billNo || row.loanContractId} 的负责人账号（必填）`, '催收案件分派', {
      inputValidator: value => (value && value.trim() ? true : '负责人不能为空')
    });
    const scope = `assign:${row.loanContractId}`;
    await assignCreditCollection(row.loanContractId, {
      requestId: requestIds.get(scope, 'credit-collection'),
      ownerId: owner.value.trim()
    });
    requestIds.clear(scope);
    modal.msgSuccess('已按版本条件分派');
    await getList();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('分派失败，请刷新后重试');
  }
}
onMounted(getList);
</script>

<style scoped>
.toolbar-shell { display: flex; align-items: center; justify-content: space-between; }
.toolbar-shell h3 { margin: 0; }
</style>
