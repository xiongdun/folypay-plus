<template>
  <div class="shop-page purchase-process">
    <div class="shop-container purchase-process__container">
      <h1>{{ t('shop.purchase.title') }}</h1>
      <el-result v-if="!process" icon="warning" :title="t('shop.purchase.notFound')" />
      <template v-else>
        <section class="shop-card purchase-process__summary">
          <p>{{ t('shop.purchase.processNo') }}: {{ process.processNo }}</p>
          <el-tag>{{ stageLabel(process.currentStage) }}</el-tag>
          <p v-if="progress">{{ t('shop.purchase.nextAction') }}: {{ codeLabel('purchaseNextAction', progress.nextAction) }}</p>
          <p v-if="process.exceptionCode" role="alert">{{ codeLabel('purchaseException', process.exceptionCode) }}</p>
        </section>

        <section v-if="pass" class="shop-card purchase-process__pass">
          <h2>{{ t('shop.purchase.visitPass') }}</h2>
          <p class="purchase-process__code">{{ pass.passCode }}</p>
          <p>{{ t('shop.purchase.expires') }}: {{ formatDateTime(pass.expiresAt) }}</p>
          <p>{{ t('shop.purchase.showStaff') }}</p>
        </section>
        <el-button v-if="process.currentStage === 'INTENT' && process.lifecycleStatus === 'ACTIVE'" class="shop-tap" type="primary" @click="newPass">
          {{ pass ? t('shop.purchase.refreshPass') : t('shop.purchase.createPass') }}
        </el-button>

        <section v-for="order in orders" :key="order.orderId" class="shop-card purchase-process__order">
          <h2>{{ t('shop.purchase.order') }} {{ order.orderNo }}</h2>
          <p>{{ order.payType === 'FULL' ? t('shop.purchase.full') : t('shop.purchase.installment') }} · {{ formatPrice(Number(order.totalAmount)) }}</p>
          <p>{{ t('shop.purchase.status') }}: {{ orderStatusLabel(customerOrderStatus(order, state.collections[order.orderNo] || [])) }}</p>
          <p v-if="order.pickupCode" class="purchase-process__pickup">
            {{ t('shop.purchase.orderPickupCode') }}: <strong class="purchase-process__pickup-code">{{ order.pickupCode }}</strong>
            <span>{{ t('shop.purchase.orderPickupCodeHint') }}</span>
          </p>
          <el-alert
            v-if="nextStepOf(order)"
            :title="t('shop.purchase.customerNextStep.title')"
            :description="nextStepHint(order)"
            :closable="false"
          />

          <template v-if="order.payType === 'FULL'">
            <div v-for="item in state.collections[order.orderNo] || []" :key="item.collectionId" class="purchase-process__row">
              <span>{{ item.sourceType === 'OFFLINE' ? t('shop.purchase.offline') : t('shop.purchase.online') }} · {{ codeLabel('purchaseChannel', item.channel) }} · {{ codeLabel('purchaseCollectionStatus', item.status) }}</span>
              <template v-if="item.sourceType === 'OFFLINE' && item.status === 'WAIT_CONFIRM'">
                <el-button class="shop-tap" type="primary" @click="confirmCollection(order.orderNo, item, true)">{{ t('shop.purchase.confirmReceipt') }}</el-button>
                <el-button class="shop-tap" @click="confirmCollection(order.orderNo, item, false)">{{ t('shop.purchase.reject') }}</el-button>
              </template>
              <el-button v-if="item.sourceType === 'ONLINE' && ['CREATED','WAIT_PAY','PROCESSING','UNKNOWN','RECOVERING'].includes(item.status)" class="shop-tap" @click="recoverOnline(order.orderNo, item)">{{ t('shop.purchase.refreshStatus') }}</el-button>
            </div>
            <el-button v-if="!hasSuccess(order.orderNo)" class="shop-tap" :loading="payingOrderNo === order.orderNo" @click="startOnline(order.orderNo)">{{ t('shop.purchase.payOnline') }}</el-button>
          </template>

          <template v-if="order.payType === 'INSTALLMENT'">
            <template v-if="isPostDelivery(order)">
              <el-alert :title="t('shop.purchase.loanStep')" :description="codeLabel('purchaseLoanStatus', order.status)" :closable="false" />
              <p v-if="order.status === 'DISBURSING' && order.loanResultMessage" role="alert" class="purchase-process__loan-message">{{ order.loanResultMessage }}</p>
              <el-button v-if="order.status === 'DISBURSING'" class="shop-tap" type="primary" :loading="retryingOrderNo === order.orderNo" @click="retryLoan(order)">
                {{ t('shop.purchase.retryLoan') }}
              </el-button>
              <el-button v-if="canViewLoanRepayment(order)" class="shop-tap" type="primary" @click="openLoanRepayment(order)">
                {{ t('shop.purchase.viewLoanRepayment') }}
              </el-button>
            </template>
            <template v-else-if="state.credit[order.orderNo]">
              <el-alert :title="t('shop.purchase.creditStep')" :description="state.credit[order.orderNo].nextStep ? codeLabel('purchaseCreditNextStep', state.credit[order.orderNo].nextStep) : '-'" :closable="false" />
              <el-button class="shop-tap" type="primary" @click="openCredit(order.orderNo)">
                {{ t('shop.purchase.continueCredit') }}
              </el-button>
            </template>
            <el-alert v-else :title="t('shop.purchase.credit.waiting')" :description="t('shop.purchase.credit.draftPending')" :closable="false" />
          </template>

          <div v-for="item in state.deliveries[order.orderNo] || []" :key="item.deliveryId" class="purchase-process__row">
            <span>{{ t('shop.purchase.delivery') }} · {{ item.recipientName }} · {{ codeLabel('purchaseDeliveryStatus', item.status) }}</span>
            <template v-if="item.status === 'WAIT_CUSTOMER_CONFIRM'">
              <el-button class="shop-tap" type="primary" @click="confirmDelivery(order.orderNo, item, true)">{{ t('shop.purchase.confirmDelivery') }}</el-button>
              <el-button class="shop-tap" @click="confirmDelivery(order.orderNo, item, false)">{{ t('shop.purchase.reject') }}</el-button>
            </template>
          </div>
          <div v-for="item in state.refunds[order.orderNo] || []" :key="item.refundId" class="purchase-process__row">
            <span>{{ t('shop.purchase.refund') }} · {{ formatPrice(Number(item.amount)) }} · {{ codeLabel('purchaseRefundStatus', item.status) }}</span>
            <template v-if="item.status === 'REGISTERED'">
              <el-button class="shop-tap" type="primary" @click="confirmRefund(order.orderNo, item, true)">{{ t('shop.purchase.confirmRefund') }}</el-button>
              <el-button class="shop-tap" @click="confirmRefund(order.orderNo, item, false)">{{ t('shop.purchase.reject') }}</el-button>
            </template>
            <el-button v-if="item.sourceType === 'ONLINE' && ['REGISTERED','PROCESSING','UNKNOWN'].includes(item.status)" class="shop-tap" @click="recoverRefund(order.orderNo, item)">{{ t('shop.purchase.refreshStatus') }}</el-button>
          </div>
        </section>

        <el-button class="shop-tap" plain :loading="loading" @click="load">{{ t('shop.purchase.refresh') }}</el-button>
        <el-button class="shop-tap" plain @click="openInstallments">{{ t('shop.purchase.myInstallments') }}</el-button>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus';
import { formatPrice } from '@/shop/utils/format';
import { useShopLabels } from '@/shop/composables/useShopLabels';
import * as api from '../api';
import { customerNextStep, customerOrderStatus } from '../next-step';
import type { Collection, CreditGrantState, Delivery, PurchaseOrder, PurchaseProcess, PurchaseProgress, Refund, VisitPass } from '../types';

const { t } = useI18n();
const { orderStatusLabel, codeLabel } = useShopLabels();
const route = useRoute();
const router = useRouter();
const loading = ref(false);
const retryingOrderNo = ref('');
const payingOrderNo = ref('');
const process = ref<PurchaseProcess | null>(null);
const pass = ref<VisitPass | null>(null);
const progress = ref<PurchaseProgress | null>(null);
const orders = ref<PurchaseOrder[]>([]);
const state = reactive<{
  collections: Record<string, Collection[]>;
  deliveries: Record<string, Delivery[]>;
  refunds: Record<string, Refund[]>;
  credit: Record<string, CreditGrantState>;
}>({ collections: {}, deliveries: {}, refunds: {}, credit: {} });

const stageLabel = (stage: string) => t(`shop.purchase.stage.${stage}`);
const formatDateTime = (value: string) => new Date(value).toLocaleString();
const hasSuccess = (orderNo: string) => (state.collections[orderNo] || []).some(item => item.status === 'SUCCESS');
const nextStepOf = (order: PurchaseOrder) =>
  customerNextStep(order, state.collections[order.orderNo] || [], state.deliveries[order.orderNo] || [], process.value);
const nextStepHint = (order: PurchaseOrder) => {
  const step = nextStepOf(order);
  return step ? t(`shop.purchase.customerNextStep.${step}`) : '';
};
const isPostDelivery = (order: PurchaseOrder) =>
  ['DISBURSING', 'LOAN_REJECTED', 'REPAYING', 'COMPLETED'].includes(order.status);
const canViewLoanRepayment = (order: PurchaseOrder) => ['REPAYING', 'COMPLETED'].includes(order.status);

async function load() {
  loading.value = true;
  try {
    const no = route.params.processNo as string;
    process.value = (await api.getPurchaseProcess(no)).data;
    progress.value = (await api.getPurchaseProgress(no)).data;
    orders.value = (await api.getProcessOrders(no)).data;
    await Promise.all(orders.value.map(async order => {
      state.collections[order.orderNo] = (await api.getCollections(order.orderNo)).data;
      state.deliveries[order.orderNo] = (await api.getDeliveries(order.orderNo)).data;
      state.refunds[order.orderNo] = (await api.getRefunds(order.orderNo)).data;
      if (order.payType === 'INSTALLMENT') {
        try {
          const credit = (await api.getCreditGrantState(order.orderNo)).data;
          if (credit) state.credit[order.orderNo] = credit;
        } catch {
          delete state.credit[order.orderNo];
        }
      }
    }));
  } catch {
    ElMessage.error(t('shop.purchase.loadFailed'));
  } finally {
    loading.value = false;
  }
}

async function newPass() {
  try {
    pass.value = (await api.generateVisitPass(process.value!.processNo)).data;
  } catch {
    ElMessage.error(t('shop.purchase.operationFailed'));
  }
}
async function confirmCollection(orderNo: string, item: Collection, confirmed: boolean) {
  await api.decideCollection(orderNo, item.collectionId, { requestId: api.purchaseRequestId('collect'), confirmed, reason: confirmed ? undefined : 'customer-disputed' });
  await load();
}
async function confirmDelivery(orderNo: string, item: Delivery, confirmed: boolean) {
  await api.decideDelivery(orderNo, item.deliveryId, { requestId: api.purchaseRequestId('delivery'), confirmed, reason: confirmed ? undefined : 'customer-disputed' });
  await load();
}
async function confirmRefund(orderNo: string, item: Refund, confirmed: boolean) {
  await api.decideRefund(orderNo, item.refundId, { requestId: api.purchaseRequestId('refund'), confirmed, reason: confirmed ? undefined : 'customer-disputed' });
  await load();
}
async function startOnline(orderNo: string) {
  if (payingOrderNo.value) {
    return;
  }
  payingOrderNo.value = orderNo;
  try {
    const activeStatuses = ['CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING'];
    let collection = (state.collections[orderNo] || []).find(
      item => item.sourceType === 'ONLINE' && activeStatuses.includes(item.status)
    );
    if (!collection) {
      collection = (await api.createOnlineCollection(orderNo, {
        requestId: api.purchaseRequestId('online'),
        channel: 'CARD'
      })).data;
    }
    if (collection.provider === 'MALL_MOCK' && collection.status !== 'SUCCESS') {
      await api.mockOnlineCollectionSuccess(orderNo, collection.collectionId);
      ElMessage.success(t('shop.purchase.onlinePaymentSuccess'));
    } else if (collection.status === 'WAIT_PAY') {
      ElMessage.info(t('shop.purchase.followProvider'));
    }
    await load();
  } catch {
    ElMessage.error(t('shop.purchase.operationFailed'));
  } finally {
    payingOrderNo.value = '';
  }
}
async function retryLoan(order: PurchaseOrder) {
  retryingOrderNo.value = order.orderNo;
  try {
    const res = await api.retryPurchaseLoan(route.params.processNo as string, order.orderNo);
    if (res.data) progress.value = res.data;
    await load();
    ElMessage.success(t('shop.purchase.loanRetrySubmitted'));
  } catch {
    ElMessage.error(t('shop.purchase.operationFailed'));
  } finally {
    retryingOrderNo.value = '';
  }
}
async function recoverOnline(orderNo: string, item: Collection) {
  if (item.provider === 'MALL_MOCK' && item.status !== 'SUCCESS') {
    await api.mockOnlineCollectionSuccess(orderNo, item.collectionId);
    ElMessage.success(t('shop.purchase.onlinePaymentSuccess'));
  } else {
    await api.recoverOnlineCollection(orderNo, item.collectionId);
  }
  await load();
}
async function recoverRefund(orderNo: string, item: Refund) {
  await api.recoverOnlineRefund(orderNo, item.refundId);
  await load();
}
async function confirmOffer(orderNo: string) {
  const credit = state.credit[orderNo];
  if (!credit?.offerId || !credit.latestVersion) return;
  await api.confirmCreditOffer(orderNo, { requestId: api.purchaseRequestId('offer'), offerId: credit.offerId, offerVersion: credit.latestVersion });
  await load();
}

function openCredit(orderNo: string) {
  router.push({ name: 'ShopPurchaseCredit', params: { processNo: route.params.processNo as string, orderNo } });
}

function openInstallments() {
  router.push({ name: 'ShopInstallments' });
}

function openLoanRepayment(order: PurchaseOrder) {
  router.push({ name: 'ShopInstallmentEntry', params: { orderNo: order.orderNo } });
}

onMounted(load);
</script>

<style lang="scss" scoped>
.purchase-process { padding-top: 12px; }
.purchase-process__container { display: grid; gap: 14px; }
.purchase-process__summary, .purchase-process__pass, .purchase-process__order { display: grid; gap: 10px; padding: 16px; border-radius: 12px; }
.purchase-process__code { font-size: 28px; font-weight: 700; letter-spacing: 1px; word-break: break-all; }
.purchase-process__pickup { display: grid; gap: 4px; }
.purchase-process__pickup-code { font-size: 22px; letter-spacing: 1px; word-break: break-all; }
.purchase-process__row { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
.purchase-process__loan-message { color: #b42318; word-break: break-word; }
.purchase-process :deep(.el-alert__title), .purchase-process :deep(.el-alert__description) { color: #374151; }
.shop-tap { min-height: 44px; }
.purchase-process :deep(.el-button--primary) { --el-button-bg-color: #2d4ea2; --el-button-border-color: #2d4ea2; --el-button-hover-bg-color: #243e82; --el-button-hover-border-color: #243e82; }
</style>
