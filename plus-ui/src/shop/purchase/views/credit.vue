<template>
  <div class="shop-page purchase-credit">
    <div class="shop-container purchase-credit__body">
      <h1>分期授信申请</h1>
      <el-alert v-if="message" :title="message" :type="messageType" :closable="false" />

      <template v-if="step === 'FORM'">
        <section class="shop-card">
          <h2>1. 个人资料</h2>
          <el-form label-position="top">
            <el-form-item label="姓名"><el-input v-model="app.customerInfo.customerName" /></el-form-item>
            <el-form-item label="手机号（+52）"><el-input v-model="app.customerInfo.mobile" /></el-form-item>
            <el-form-item label="CURP"><el-input v-model="app.customerInfo.curp" /></el-form-item>
            <el-form-item label="RFC"><el-input v-model="app.customerInfo.rfc" /></el-form-item>
            <el-form-item label="INE"><el-input v-model="app.customerInfo.ine" /></el-form-item>
            <el-form-item label="证件号"><el-input v-model="app.customerInfo.documentNumber" /></el-form-item>
            <el-form-item label="出生日期"><el-date-picker v-model="app.customerInfo.birthday" value-format="YYYY-MM-DD" /></el-form-item>
            <el-form-item label="邮箱"><el-input v-model="app.customerInfo.email" /></el-form-item>
            <h2>2. 住址</h2>
            <el-form-item label="州"><el-input v-model="app.addresses[0].state" /></el-form-item>
            <el-form-item label="市"><el-input v-model="app.addresses[0].municipality" /></el-form-item>
            <el-form-item label="社区"><el-input v-model="app.addresses[0].colonia" /></el-form-item>
            <el-form-item label="街道"><el-input v-model="app.addresses[0].street" /></el-form-item>
            <el-form-item label="门牌号"><el-input v-model="app.addresses[0].numExterior" /></el-form-item>
            <el-form-item label="邮编"><el-input v-model="app.addresses[0].postalCode" maxlength="5" /></el-form-item>
            <h2>3. 工作与收入</h2>
            <el-form-item label="工作类型"><el-input v-model="app.employments[0].employmentType" /></el-form-item>
            <el-form-item label="职业"><el-input v-model="app.employments[0].occupation" /></el-form-item>
            <el-form-item label="月收入"><el-input-number v-model="app.finances[0].amount" :min="1" /></el-form-item>
            <h2>4. 联系人与银行账户</h2>
            <el-form-item label="联系人名字"><el-input v-model="app.contacts[0].firstName" /></el-form-item>
            <el-form-item label="关系"><el-input v-model="app.contacts[0].relationship" /></el-form-item>
            <el-form-item label="联系人手机"><el-input v-model="app.contacts[0].mobile" /></el-form-item>
            <el-checkbox v-model="app.contacts[0].informed">联系人已知情</el-checkbox>
            <el-form-item label="CLABE"><el-input v-model="app.banks[0].clabe" /></el-form-item>
            <el-form-item label="银行代码"><el-input v-model="app.banks[0].bankCode" /></el-form-item>
            <h2>5. 证件与授权</h2>
            <input type="file" accept="image/*" @change="uploadDoc($event, 'INE_FRONT', 'DOCUMENT_FRONT')" />
            <input type="file" accept="image/*" @change="uploadDoc($event, 'INE_BACK', 'DOCUMENT_BACK')" />
            <el-checkbox v-model="consent">我已阅读并同意授信及个人信息处理授权</el-checkbox>
            <div class="purchase-credit__actions">
              <el-button class="shop-tap" @click="saveDraft">保存草稿</el-button>
              <el-button class="shop-tap" type="primary" @click="submit">正式提交</el-button>
            </div>
          </el-form>
        </section>
      </template>

      <template v-else-if="step === 'IDENTITY'">
        <section class="shop-card">
          <h2>身份验证</h2>
          <p>请先上传正反面证件。OCR 使用证件正面；活体和人脸按原生采集返回的受控证据提交。</p>
          <input type="file" accept="image/*" @change="uploadDoc($event, 'INE_FRONT', 'DOCUMENT_FRONT')" />
          <el-button class="shop-tap" @click="identity('OCR')">执行 OCR</el-button>
          <p>OCR：{{ identityStatus.OCR || '未开始' }}；活体：{{ identityStatus.LIVENESS || '未开始' }}；人证：{{ identityStatus.FACE_MATCH || '未开始' }}</p>
          <el-form label-position="top">
            <el-button class="shop-tap" @click="identity('LIVENESS')">提交活体核验</el-button>
            <el-button class="shop-tap" @click="identity('FACE_MATCH')">提交人证核验</el-button>
          </el-form>
          <el-button class="shop-tap" @click="load">刷新状态</el-button>
        </section>
      </template>

      <template v-else-if="step === 'CONFIRM'">
        <section class="shop-card">
          <h2>确认核准方案</h2>
          <pre>{{ JSON.stringify(state?.plan, null, 2) }}</pre>
          <el-button class="shop-tap" type="primary" @click="confirmOffer">确认此方案版本</el-button>
        </section>
      </template>

      <template v-else-if="step === 'SIGN'">
        <section class="shop-card">
          <h2>签署合同</h2>
          <p>合同编号 {{ state?.contractId }}，版本 {{ state?.contractVersion }}。</p>
          <input type="file" @change="uploadSignature" />
          <el-button class="shop-tap" type="primary" @click="sign">使用上传的签署证据签署</el-button>
        </section>
      </template>

      <template v-else-if="step === 'PAY'">
        <section class="shop-card">
          <h2>支付首付</h2>
          <el-button class="shop-tap" type="primary" @click="pay">发起首付支付</el-button>
          <p v-if="payment">支付单 {{ payment.paymentNo }}：{{ payment.status }}</p>
          <el-button v-if="payment" class="shop-tap" @click="recoverPayment">查询原支付结果</el-button>
        </section>
      </template>

      <template v-else>
        <section class="shop-card">
          <h2>{{ state?.nextStep || '等待处理' }}</h2>
          <p>{{ state?.riskResult || state?.latestVersionStatus }}</p>
          <el-button class="shop-tap" @click="load">刷新状态</el-button>
        </section>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus';
import { createEmptyApplication, buildSubmitPayload } from '@/shop/installment/model';
import { validateInstallmentApplication } from '@/shop/installment/validation';
import { startInstallmentDownPayment, uploadInstallmentFile, startInstallmentIdentity, getInstallmentIdentity, recoverInstallmentPayment } from '@/shop/installment/api';
import * as purchaseApi from '../api';
import type { CreditGrantState } from '../types';

const route = useRoute();
const processNo = route.params.processNo as string;
const orderNo = route.params.orderNo as string;
const app = reactive<any>(createEmptyApplication('es'));
const consent = ref(false);
const state = ref<CreditGrantState | null>(null);
const loading = ref(false);
const message = ref('');
const messageType = ref<'success' | 'warning' | 'error' | 'info'>('info');
const uploaded = reactive<Record<string, any>>({});
const signature = ref<any>(null);
const payment = ref<any>(null);
const mode = ref<'FORM' | 'IDENTITY'>('FORM');
const evidence = reactive<Record<string, { ref: string; sha: string }>>({
  LIVENESS: { ref: '', sha: '' }, FACE_MATCH: { ref: '', sha: '' }
});
const identityStatus = reactive<Record<string, string>>({});
const step = computed(() => {
  if (!state.value) return 'WAIT';
  if (!state.value.latestVersion) return 'WAIT';
  if (state.value.latestVersionStatus === 'DRAFT' || state.value.nextStep === 'SUBMIT') return mode.value;
  if (state.value.nextStep === 'CONFIRM') return 'CONFIRM';
  if (state.value.nextStep === 'SIGN') return 'SIGN';
  if (state.value.nextStep === 'DOWN_PAYMENT') return 'PAY';
  if (state.value.nextStep === 'IDENTITY') return 'IDENTITY';
  return 'WAIT';
});

async function load() {
  loading.value = true;
  try {
    state.value = (await purchaseApi.getCreditGrantState(orderNo)).data;
    const p = (await purchaseApi.getPurchaseProgress(processNo)).data;
    if (p.creditNextStep) state.value = { ...(state.value || {}), nextStep: p.creditNextStep } as CreditGrantState;
    if (state.value.nextStep === 'SUBMIT' && state.value.latestVersionStatus === 'DRAFT') mode.value = 'FORM';
    if (state.value.nextStep === 'IDENTITY') await refreshIdentities();
  } catch (e: any) {
    show('加载失败：' + (e?.message || '请稍后重试'), 'error');
  } finally { loading.value = false; }
}
function identityKey(type: string) { return `purchase-credit:identity:${orderNo}:${type}`; }
async function refreshIdentities() {
  for (const type of ['OCR', 'LIVENESS', 'FACE_MATCH'] as const) {
    const requestId = localStorage.getItem(identityKey(type));
    if (!requestId) continue;
    try {
      const result = (await getInstallmentIdentity(orderNo, requestId)).data;
      identityStatus[type] = result.status;
      if (result.status === 'PASS' && type === 'LIVENESS' && result.captureResourceRef && result.captureSha256) {
        evidence.FACE_MATCH = { ref: result.captureResourceRef, sha: result.captureSha256 };
      }
    } catch { /* 原请求号失效时保持可重新发起 */ }
  }
}
function show(text: string, type: typeof messageType.value = 'info') { message.value = text; messageType.value = type; }
async function uploadDoc(event: Event, docType: string, evidenceType: any) {
  const file = (event.target as HTMLInputElement).files?.[0];
  if (!file) return;
  try {
    const receipt = (await uploadInstallmentFile(file, orderNo, evidenceType)).data;
    uploaded[docType] = receipt;
    app.documents = [...app.documents.filter((d: any) => d.docType !== docType),
      { docType, fileUrl: receipt.evidenceResourceRef, evidenceSha256: receipt.evidenceSha256, documentHash: receipt.documentHash }];
    show('文件已上传', 'success');
  } catch (e: any) { show('上传失败：' + (e?.message || ''), 'error'); }
}
async function uploadSignature(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0];
  if (!file) return;
  try {
    signature.value = (await uploadInstallmentFile(file, orderNo, 'SIGNATURE')).data;
    show('签署证据已上传', 'success');
  } catch (e: any) { show('上传失败', 'error'); }
}
function prepare() {
  app.consents = consent.value ? [{ consentType: 'CREDIT_PRIVACY', noticeVersion: 'v1', consentMethod: 'EXPRESS', consentTime: new Date().toISOString() }] : [];
  const errors = validateInstallmentApplication(app);
  if (Object.keys(errors).length) {
    show('请补全资料：' + Object.values(errors).join('，'), 'error');
    return false;
  }
  return true;
}
async function saveDraft() {
  if (!prepare()) return;
  try {
    await purchaseApi.saveCreditDraft(orderNo, { requestId: purchaseApi.purchaseRequestId('draft'), application: buildSubmitPayload(app, 'draft') });
    show('草稿已保存，请完成身份验证后正式提交', 'success');
    mode.value = 'IDENTITY';
    await load();
  }
  catch (e: any) { show('保存失败：' + (e?.message || ''), 'error'); }
}
async function submit() {
  if (!prepare()) return;
  try {
    const requestId = purchaseApi.purchaseRequestId('submit');
    await purchaseApi.submitCreditApplication(orderNo, { requestId, application: buildSubmitPayload(app, requestId) });
    show('资料已正式提交，等待风控', 'success'); await load();
  } catch (e: any) { show('提交失败：' + (e?.message || ''), 'error'); }
}
async function identity(type: 'OCR' | 'LIVENESS' | 'FACE_MATCH') {
  try {
    const front = uploaded.INE_FRONT;
    const requestId = localStorage.getItem(identityKey(type)) || purchaseApi.purchaseRequestId('id');
    const payload: any = { verificationType: type, verificationRequestId: requestId };
    if (type === 'OCR') {
      if (!front) return show('请先上传证件正面', 'warning');
      Object.assign(payload, { evidenceResourceRef: front.evidenceResourceRef, evidenceSha256: front.evidenceSha256, documentHash: front.documentHash });
    } else {
      const proof = type === 'FACE_MATCH' ? evidence.FACE_MATCH : evidence[type];
      if (!proof.ref || !proof.sha) return show(type === 'FACE_MATCH' ? '请先完成活体核验' : '缺少活体证据', 'warning');
      Object.assign(payload, { evidenceResourceRef: proof.ref, evidenceSha256: proof.sha });
    }
    localStorage.setItem(identityKey(type), requestId);
    const result = (await startInstallmentIdentity(orderNo, payload)).data;
    identityStatus[type] = result.status;
    if (result.actionUrl) window.open(result.actionUrl, '_blank', 'noopener');
    show('身份验证已提交，请完成采集后回来刷新状态', 'success');
    await refreshIdentities();
    if (identityStatus.FACE_MATCH === 'PASS') await load();
  } catch (e: any) { show('身份验证失败：' + (e?.message || ''), 'error'); }
}
async function confirmOffer() {
  if (!state.value?.offerId) return;
  try {
    await purchaseApi.confirmCreditOffer(orderNo, { requestId: purchaseApi.purchaseRequestId('offer'), offerId: state.value.offerId, offerVersion: state.value.latestVersion! });
    show('方案已确认', 'success'); await load();
  } catch (e: any) { show('确认失败：' + (e?.message || ''), 'error'); }
}
async function sign() {
  if (!signature.value || !state.value?.offerId || !state.value.contractId || !state.value.contractVersion) return show('请先上传签署证据', 'warning');
  try {
    await purchaseApi.signCreditOffer(orderNo, { requestId: purchaseApi.purchaseRequestId('sign'), offerId: state.value.offerId, offerVersion: state.value.latestVersion!, contractId: state.value.contractId, contractVersion: state.value.contractVersion, evidenceResourceRef: signature.value.evidenceResourceRef, evidenceSha256: signature.value.evidenceSha256 });
    show('合同已签署生效', 'success'); await load();
  } catch (e: any) { show('签署失败：' + (e?.message || ''), 'error'); }
}
async function pay() {
  try {
    payment.value = (await startInstallmentDownPayment(orderNo, { requestId: purchaseApi.purchaseRequestId('down'), channel: 'PAY_PAGE' })).data;
    show('支付已发起，请以最终结果为准', 'info');
  } catch (e: any) { show('发起首付失败：' + (e?.message || ''), 'error'); }
}
async function recoverPayment() {
  if (!payment.value?.paymentNo) return;
  try {
    payment.value = (await recoverInstallmentPayment(orderNo, payment.value.paymentNo)).data;
  } catch { show('查询失败，请稍后重试', 'error'); }
}
onMounted(load);
</script>

<style lang="scss" scoped>
.purchase-credit { padding-top: 12px; }
.purchase-credit__body { display: grid; gap: 14px; }
.purchase-credit .shop-card { padding: 16px; background: var(--shop-color-card); border-radius: 12px; }
.purchase-credit__actions { display: flex; gap: 10px; margin-top: 16px; }
.shop-tap { min-height: 44px; }
</style>
