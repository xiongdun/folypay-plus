<template>
  <div class="p-2 page-shell credit-collection-detail">
    <el-page-header title="返回催收队列" @back="goBack"><template #content>催收详情 {{ detail?.loanContract?.billNo || route.params.loanContractId }}</template></el-page-header>
    <div v-loading="loading">
      <template v-if="detail">
        <el-card shadow="hover" class="summary-card">
          <div class="summary-head">
            <div>
              <h3>{{ detail.loanContract.billNo }} <credit-status-tag :value="detail.collectionCase?.status || 'OPEN'" /></h3>
              <p>负责人：{{ detail.collectionCase?.ownerName || detail.collectionCase?.ownerId || '未领取' }} · 下次跟进：{{ parseTime(detail.collectionCase?.nextFollowTime) || '-' }}</p>
            </div>
            <div class="actions">
              <el-button v-if="!detail.collectionCase" v-hasPermi="['credit:collection:claim']" type="success" :loading="acting" @click="claim">领取案件</el-button>
              <el-button v-hasPermi="['credit:collection:add']" type="primary" :disabled="detail.collectionCase?.ownerId !== userStore.name" @click="followupVisible = true">新增人工催收记录</el-button>
              <el-button v-hasPermi="['credit:collection:add']" type="success" @click="structuredVisible = true">结构化催记</el-button>
              <el-button v-hasPermi="['credit:collection:reassign']" type="warning" @click="reassignCase">重分配案件</el-button>
            </div>
          </div>
          <el-alert v-if="detail.collectionCase?.ownerId && detail.collectionCase.ownerId !== userStore.name" type="warning" :closable="false" title="案件已由其他负责人领取；仍可查看，但不能以当前账号登记或领取，避免覆盖归属。" />
          <el-descriptions :column="3" border class="section-gap">
            <el-descriptions-item label="借据ID">{{ detail.loanContract.loanContractId }}</el-descriptions-item>
            <el-descriptions-item label="客户ID">{{ detail.loanContract.customerId }}</el-descriptions-item>
            <el-descriptions-item label="本金">{{ creditAmount(detail.loanContract.principal, detail.loanContract.currency) }}</el-descriptions-item>
            <el-descriptions-item label="借据状态">{{ creditStatusLabel(detail.loanContract.bizStatus) }}</el-descriptions-item>
            <el-descriptions-item label="合同号">{{ detail.loanContract.contractNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="领取时间">{{ parseTime(detail.collectionCase?.assignedTime) || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <credit-detail-section title="还款计划与逾期" :empty="!detail.schedules.length">
          <el-table :data="detail.schedules" border size="small">
            <el-table-column label="期次" prop="period" width="65" /><el-table-column label="到期日" prop="dueDate" width="170" /><el-table-column label="本金" prop="principal" width="95" /><el-table-column label="利息" prop="interest" width="90" /><el-table-column label="费用" prop="fee" width="85" /><el-table-column label="罚息" prop="overdueFee" width="95" /><el-table-column label="剩余应还" prop="remainAmount" width="105" />
            <el-table-column label="计划状态" width="110"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
            <el-table-column label="逾期天数" prop="overdueDays" width="95" />
          </el-table>
        </credit-detail-section>

        <credit-detail-section title="催收时间线（仅追加）" :empty="!detail.records.length" empty-text="暂无催收记录">
          <el-table :data="detail.records" border size="small" class="data-table">
            <el-table-column label="时间" prop="createTime" width="170" />
            <el-table-column label="方式" width="90"><template #default="{ row }"><dict-tag :options="collection_type" :value="row.collectionType" /></template></el-table-column>
            <el-table-column label="结果" prop="collectionResult" min-width="120" /><el-table-column label="内容" prop="content" min-width="220" show-overflow-tooltip />
            <el-table-column label="真实来源" width="170"><template #default="{ row }"><credit-status-tag :value="row.recordSource" /></template></el-table-column>
            <el-table-column label="渠道发送结果" width="170"><template #default="{ row }">{{ row.deliveryStatus === 'MANUAL_REGISTERED' ? '未调用真实渠道' : creditStatusLabel(row.deliveryStatus) }}</template></el-table-column>
            <el-table-column label="承诺还款" prop="promiseDate" width="170" /><el-table-column label="下次跟进" prop="nextFollowTime" width="170" />
            <el-table-column label="操作人" prop="collector" width="105" />
            <el-table-column label="受控附件" width="90" fixed="right" align="center">
              <template #default="{ row }">
                <el-tooltip v-if="row.attachmentUrl" content="查看附件" placement="top">
                  <el-button v-hasPermi="['credit:collection:attachment']" link type="warning" icon="Paperclip" @click="openAttachment(row.recordId)"></el-button>
                </el-tooltip>
                <span v-else>-</span>
              </template>
            </el-table-column>
          </el-table>
        </credit-detail-section>

        <credit-detail-section title="还款承诺跟踪" :empty="!promises.length" empty-text="暂无还款承诺">
          <el-table :data="promises" border size="small" class="data-table">
            <el-table-column label="承诺编号" prop="promiseNo" width="170" />
            <el-table-column label="承诺日期" prop="promiseDate" width="130" />
            <el-table-column label="金额" prop="promiseAmount" width="110" />
            <el-table-column label="渠道" prop="contactChannel" width="110" />
            <el-table-column label="状态" prop="promiseStatus" width="110" />
            <el-table-column label="催收员" prop="collectorId" width="110" />
            <el-table-column label="兑现/违约时间" width="180">
              <template #default="{ row }">{{ row.keptTime || row.brokenTime || '-' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right" align="center">
              <template #default="{ row }">
                <el-tooltip v-if="row.promiseStatus === 'ACTIVE'" content="登记兑现" placement="top">
                  <el-button v-hasPermi="['credit:collection:promise']" link type="success" icon="CircleCheck" @click="markKept(row as CreditCollectionPromiseVO)"></el-button>
                </el-tooltip>
                <el-tooltip v-if="row.promiseStatus === 'ACTIVE'" content="取消" placement="top">
                  <el-button v-hasPermi="['credit:collection:promise']" link type="danger" icon="CircleClose" @click="cancelPromise(row as CreditCollectionPromiseVO)"></el-button>
                </el-tooltip>
              </template>
            </el-table-column>
          </el-table>
          <el-button v-if="detail.collectionCase?.caseId" v-hasPermi="['credit:collection:promise']" type="primary" size="small" class="mt-2" @click="promiseVisible = true">新增承诺跟踪</el-button>
        </credit-detail-section>

        <credit-detail-section title="分案与重分配记录" :empty="!assignments.length" empty-text="暂无分案记录">
          <el-table :data="assignments" border size="small">
            <el-table-column label="时间" prop="assignedTime" width="170" />
            <el-table-column label="类型" prop="assignmentType" width="120" />
            <el-table-column label="原负责人" prop="fromOwnerId" width="120" />
            <el-table-column label="新负责人" prop="toOwnerId" width="120" />
            <el-table-column label="队列" prop="toQueueCode" width="120" />
            <el-table-column label="策略版本" prop="strategyVersion" width="110" />
            <el-table-column label="原因" prop="reason" min-width="180" show-overflow-tooltip />
            <el-table-column label="操作人" prop="assignedBy" width="110" />
          </el-table>
        </credit-detail-section>
      </template>
    </div>

    <el-dialog v-model="followupVisible" title="新增人工催收记录" width="720px">
      <el-alert type="warning" :closable="false" title="人工登记 WhatsApp/SMS 等跟进只保存人工记录，不调用供应商发送，不展示发送成功回执。" />
      <el-form label-width="140px" class="dialog-form">
        <el-form-item label="关联计划"><el-select v-model="followupForm.scheduleId" clearable style="width: 100%"><el-option v-for="item in detail?.schedules || []" :key="item.scheduleId" :label="`第${item.period}期 · ${item.bizStatus} · 剩余${item.remainAmount}`" :value="item.scheduleId" /></el-select></el-form-item>
        <el-form-item label="催收方式" required><el-select v-model="followupForm.collectionType" style="width: 100%"><el-option v-for="item in collection_type" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
        <el-form-item label="催收结果" required><el-input v-model="followupForm.collectionResult" placeholder="如：已联系/未接通/承诺还款" /></el-form-item>
        <el-form-item label="催收内容" required><el-input v-model="followupForm.content" type="textarea" :rows="3" maxlength="2000" show-word-limit /></el-form-item>
        <el-form-item label="承诺还款日"><el-date-picker v-model="followupForm.promiseDate" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
        <el-form-item label="下次跟进时间"><el-date-picker v-model="followupForm.nextFollowTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
        <el-form-item label="受控附件地址"><el-input v-model="followupForm.attachmentUrl" placeholder="受控文件地址/引用（可选）" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="followupForm.remark" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="followupVisible = false">取消</el-button><el-button v-hasPermi="['credit:collection:add']" type="primary" :loading="acting" @click="submitFollowup">保存追加记录</el-button></template>
    </el-dialog>

    <el-dialog v-model="structuredVisible" title="结构化催记" width="760px">
      <el-alert type="info" :closable="false" title="结构化字段决定承诺、投诉、失联与非本人联系结果；文本仅作补充证据，重复提交按请求号幂等。" />
      <el-form label-width="140px" class="dialog-form">
        <el-row :gutter="16">
          <el-col :span="12"><el-form-item label="触达方式" required><el-select v-model="structuredForm.collectionType" style="width: 100%"><el-option v-for="item in collection_type" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="联系人身份" required><el-select v-model="structuredForm.contactIdentity" style="width: 100%"><el-option label="本人" value="SELF" /><el-option label="第三方" value="THIRD_PARTY" /><el-option label="非本人" value="NON_SELF" /><el-option label="未知" value="UNKNOWN" /></el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="联系结果" required><el-select v-model="structuredForm.contactResult" style="width: 100%"><el-option label="接通" value="CONNECTED" /><el-option label="未接通" value="NO_ANSWER" /><el-option label="承诺还款" value="PROMISE_PAY" /><el-option label="失联" value="LOST_CONTACT" /><el-option label="投诉" value="COMPLAINT" /><el-option label="空号" value="WRONG_NUMBER" /><el-option label="部分还款" value="PARTIAL_REPAYMENT" /></el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="投诉/失联"><el-checkbox v-model="structuredForm.complaintFlag">投诉</el-checkbox><el-checkbox v-model="structuredForm.lostContactFlag">失联</el-checkbox></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="承诺日期"><el-date-picker v-model="structuredForm.promiseDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="承诺金额"><el-input-number v-model="structuredForm.promiseAmount" :min="0" :precision="2" /></el-form-item></el-col>
        </el-row>
        <el-form-item label="补充内容"><el-input v-model="structuredForm.content" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="下次跟进"><el-date-picker v-model="structuredForm.nextFollowTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="structuredVisible = false">取消</el-button>
        <el-button v-hasPermi="['credit:collection:add']" type="primary" :loading="acting" @click="submitStructuredRecord">保存结构化催记</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="promiseVisible" title="新增还款承诺跟踪" width="520px">
      <el-form label-width="120px">
        <el-form-item label="承诺日期" required><el-date-picker v-model="promiseForm.promiseDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <el-form-item label="承诺金额" required><el-input-number v-model="promiseForm.promiseAmount" :min="0.01" :precision="2" /></el-form-item>
        <el-form-item label="联系渠道"><el-input v-model="promiseForm.contactChannel" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="promiseVisible = false">取消</el-button>
        <el-button v-hasPermi="['credit:collection:promise']" type="primary" :loading="acting" @click="submitPromise">保存承诺</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, toRefs } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import modal from '@/plugins/modal';
import { useUserStore } from '@/store/modules/user';
import { useDict } from '@/utils/dict';
import { parseTime } from '@/utils/ruoyi';
import {
  cancelCreditCollectionPromise,
  claimCreditCollection,
  createCreditCollectionPromise,
  followupCreditCollection,
  getCreditCollection,
  getCreditCollectionAttachment,
  listCreditCollectionAssignments,
  listCreditCollectionPromises,
  markCreditCollectionPromiseKept,
  reassignCreditCollectionCase,
  submitStructuredCollectionRecord
} from '@/api/credit/collection';
import type {
  CreditCollectionAssignmentVO,
  CreditCollectionDetailVO,
  CreditCollectionFollowupCommand,
  CreditCollectionPromiseForm,
  CreditCollectionPromiseVO,
  StructuredCollectionRecordForm
} from '@/api/credit/collection/types';
import { creditAmount, creditStatusLabel } from '@/views/credit/shared/creditBusiness';
import CreditDetailSection from '@/views/credit/shared/components/CreditDetailSection.vue';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import { IdempotentRequestIds } from '@/views/credit/payment/paymentBusiness';

const route = useRoute();
const router = useRouter();
const userStore = useUserStore();
const { collection_type } = toRefs<any>(useDict('collection_type'));
const loading = ref(true);
const acting = ref(false);
const detail = ref<CreditCollectionDetailVO>();
const followupVisible = ref(false);
const requestIds = new IdempotentRequestIds();
const loanContractId = computed(() => String(route.params.loanContractId));
const emptyFollowup = (): CreditCollectionFollowupCommand => ({
  requestId: '', scheduleId: undefined, collectionType: 'CALL', collectionResult: '',
  promiseDate: '', content: '', attachmentUrl: '', nextFollowTime: '', remark: ''
});
const followupForm = reactive<CreditCollectionFollowupCommand>(emptyFollowup());
const structuredVisible = ref(false);
const promiseVisible = ref(false);
const promises = ref<CreditCollectionPromiseVO[]>([]);
const assignments = ref<CreditCollectionAssignmentVO[]>([]);
const structuredForm = reactive<StructuredCollectionRecordForm>({
  requestId: '',
  loanContractId: '',
  collectionType: 'CALL',
  contactIdentity: 'SELF',
  contactResult: '',
  content: ''
});
const promiseForm = reactive<CreditCollectionPromiseForm>({
  caseId: '',
  loanContractId: '',
  promiseDate: '',
  promiseAmount: undefined,
  contactChannel: 'CALL'
});

async function load() {
  loading.value = true;
  try {
    detail.value = (await getCreditCollection(loanContractId.value)).data;
    const caseId = detail.value?.collectionCase?.caseId;
    if (caseId) {
      promises.value = (await listCreditCollectionPromises(caseId)).data || [];
      assignments.value = (await listCreditCollectionAssignments(caseId)).data || [];
    } else {
      promises.value = [];
      assignments.value = [];
    }
  } catch {
    modal.msgError('催收详情加载失败');
  } finally {
    loading.value = false;
  }
}

async function claim() {
  if (acting.value) return;
  acting.value = true;
  const scope = `claim:${loanContractId.value}`;
  try {
    await claimCreditCollection(loanContractId.value, { requestId: requestIds.get(scope, 'credit-collection') });
    requestIds.clear(scope);
    modal.msgSuccess('领取成功；若并发被他人领取，将展示最新归属');
    await load();
  } catch {
    modal.msgError('领取失败，请刷新查看最新归属');
    await load();
  } finally {
    acting.value = false;
  }
}

async function submitFollowup() {
  if (!detail.value || acting.value) return;
  if (!followupForm.collectionType || !followupForm.collectionResult?.trim() || !followupForm.content?.trim()) {
    modal.msgWarning('请填写催收方式、结果和内容');
    return;
  }
  acting.value = true;
  const scope = `followup:${loanContractId.value}`;
  try {
    await followupCreditCollection(loanContractId.value, {
      ...followupForm,
      requestId: requestIds.get(scope, 'credit-collection'),
      collectionResult: followupForm.collectionResult.trim(),
      content: followupForm.content.trim(),
      promiseDate: followupForm.promiseDate || undefined,
      nextFollowTime: followupForm.nextFollowTime || undefined,
      attachmentUrl: followupForm.attachmentUrl?.trim() || undefined
    });
    requestIds.clear(scope);
    Object.assign(followupForm, emptyFollowup());
    followupVisible.value = false;
    modal.msgSuccess('人工催收记录已追加，正在回查最新时间线');
    await load();
  } catch {
    modal.msgError('催收登记失败，可使用同一请求号重试，不会重复追加记录');
  } finally {
    acting.value = false;
  }
}

async function submitStructuredRecord() {
  if (acting.value) return;
  if (!detail.value || !structuredForm.collectionType || !structuredForm.contactResult) {
    modal.msgWarning('请填写触达方式与联系结果');
    return;
  }
  acting.value = true;
  const scope = `structured:${loanContractId.value}`;
  try {
    await submitStructuredCollectionRecord({
      ...structuredForm,
      loanContractId: detail.value.loanContract.loanContractId,
      customerId: detail.value.loanContract.customerId,
      caseId: detail.value.collectionCase?.caseId,
      requestId: requestIds.get(scope, 'credit-collection'),
      promiseDate: structuredForm.promiseDate || undefined,
      nextFollowTime: structuredForm.nextFollowTime || undefined
    });
    requestIds.clear(scope);
    structuredVisible.value = false;
    modal.msgSuccess('结构化催记已受理，正在回查最新时间线');
    await load();
  } catch {
    modal.msgError('结构化催记失败，可使用同一请求号重试，不会重复入账');
  } finally {
    acting.value = false;
  }
}

async function submitPromise() {
  if (!detail.value?.collectionCase?.caseId) {
    modal.msgWarning('当前案件缺少分案案件ID，请先完成自动分案或领取');
    return;
  }
  if (!promiseForm.promiseDate || !promiseForm.promiseAmount) {
    modal.msgWarning('承诺日期与金额不能为空');
    return;
  }
  if (acting.value) return;
  acting.value = true;
  try {
    await createCreditCollectionPromise({
      ...promiseForm,
      caseId: detail.value.collectionCase.caseId,
      loanContractId: detail.value.loanContract.loanContractId,
      customerId: detail.value.loanContract.customerId
    });
    promiseVisible.value = false;
    modal.msgSuccess('还款承诺已创建并提升跟进优先级');
    await load();
  } finally {
    acting.value = false;
  }
}

async function markKept(row: CreditCollectionPromiseVO) {
  const amount = window.prompt('实际还款金额', String(row.promiseAmount ?? '')) || '';
  if (!amount.trim()) return;
  await markCreditCollectionPromiseKept(row.promiseId, {
    caseId: row.caseId,
    loanContractId: row.loanContractId,
    repaidAmount: Number(amount)
  });
  modal.msgSuccess('承诺兑现已登记，正在回查最新记录');
  await load();
}

async function cancelPromise(row: CreditCollectionPromiseVO) {
  const reason = window.prompt('取消原因', '客户协商或重复登记') || '';
  if (!reason.trim()) return;
  await cancelCreditCollectionPromise(row.promiseId, {
    caseId: row.caseId,
    loanContractId: row.loanContractId,
    reason
  });
  modal.msgSuccess('承诺已取消');
  await load();
}

async function reassignCase() {
  const caseId = detail.value?.collectionCase?.caseId;
  if (!caseId) {
    modal.msgWarning('当前案件尚未分案，无法重分配');
    return;
  }
  const owner = window.prompt('新的负责人账号', '') || '';
  if (!owner.trim()) return;
  await reassignCreditCollectionCase(caseId, owner.trim());
  modal.msgSuccess('案件已重分配，正在回查最新归属');
  await load();
}

async function openAttachment(recordId: string | number) {
  try {
    const response = await getCreditCollectionAttachment(loanContractId.value, recordId);
    const url = response.data?.attachmentUrl;
    if (!url) {
      modal.msgWarning('该记录没有可用附件');
      return;
    }
    window.open(url, '_blank', 'noopener,noreferrer');
  } catch {
    modal.msgError('附件读取失败或权限不足（已记录访问审计）');
  }
}

function goBack() {
  void router.push('/credit/collection');
}
onMounted(load);
</script>

<style scoped>
.summary-card { margin: 12px 0; }
.summary-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; }
.summary-head h3 { margin: 0 0 6px; }
.summary-head p { margin: 0 0 12px; color: var(--el-text-color-secondary); }
.actions { display: flex; flex-wrap: wrap; gap: 8px; justify-content: flex-end; }
.section-gap { margin-top: 12px; }
.dialog-form { margin-top: 12px; }
</style>
