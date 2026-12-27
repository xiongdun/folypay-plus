<template>
  <section class="application-form shop-card" aria-labelledby="application-form-title">
    <h2 id="application-form-title">{{ t('shop.installment.step.draft') }}</h2>

    <el-alert
      v-if="store.draftConflict"
      class="application-form__alert"
      type="warning"
      :title="t('shop.installment.conflict.title')"
      :description="t('shop.installment.conflict.description')"
      :closable="false"
      show-icon
    />
    <el-button v-if="store.draftConflict" class="shop-tap application-form__recover" plain @click="recoverDraft">
      {{ t('shop.installment.conflict.recover') }}
    </el-button>
    <el-alert v-else-if="store.errorCode" class="application-form__alert" type="error" :title="errorText(store.errorCode)" :closable="false" show-icon />

    <div class="application-form__sections" role="tablist" :aria-label="t('shop.installment.step.draft')">
      <button
        v-for="(item, index) in sections"
        :key="item"
        type="button"
        role="tab"
        class="shop-tap"
        :aria-selected="store.activeSection === item"
        :class="{ 'is-active': store.activeSection === item }"
        @click="store.setActiveSection(item)"
      >
        {{ index + 1 }}. {{ t(`shop.installment.section.${item.toLowerCase()}`) }}
      </button>
    </div>

    <el-form label-position="top" :model="store.application" @submit.prevent @change="onFieldChange" @copy="onClipboard" @paste="onClipboard">
      <div v-show="store.activeSection === 'PERSONAL'" role="tabpanel" class="application-form__grid">
        <el-form-item :label="t('shop.installment.form.name')" :error="fieldError('customerInfo.customerName')">
          <el-input id="customerInfo-customerName" v-model="store.application.customerInfo.customerName" autocomplete="name" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.mobile')" :error="fieldError('customerInfo.mobile')">
          <el-input id="customerInfo-mobile" v-model="store.application.customerInfo.mobile" type="tel" autocomplete="tel" placeholder="+52" />
        </el-form-item>
        <el-form-item label="CURP" :error="fieldError('customerInfo.curp')">
          <el-input id="customerInfo-curp" v-model="store.application.customerInfo.curp" maxlength="18" autocomplete="off" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.ine')" :error="fieldError('customerInfo.ine')">
          <el-input id="customerInfo-ine" v-model="store.application.customerInfo.ine" inputmode="numeric" maxlength="18" autocomplete="off" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.documentNumber')" :error="fieldError('customerInfo.documentNumber')">
          <el-input id="customerInfo-documentNumber" v-model="store.application.customerInfo.documentNumber" autocomplete="off" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.rfc')" :error="fieldError('customerInfo.rfc')">
          <el-input id="customerInfo-rfc" v-model="store.application.customerInfo.rfc" maxlength="13" autocomplete="off" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.birthday')" :error="fieldError('customerInfo.birthday')">
          <el-date-picker
            id="customerInfo-birthday"
            v-model="store.application.customerInfo.birthday"
            class="application-form__wide"
            type="date"
            value-format="YYYY-MM-DD"
            :placeholder="t('shop.installment.form.birthday')"
          />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.email')" :error="fieldError('customerInfo.email')">
          <el-input id="customerInfo-email" v-model="store.application.customerInfo.email" type="email" autocomplete="email" />
        </el-form-item>
      </div>

      <div v-show="store.activeSection === 'ADDRESS'" role="tabpanel" class="application-form__grid">
        <el-form-item :label="t('shop.installment.form.state')" :error="fieldError('addresses.0.state')">
          <el-input id="addresses-0-state" v-model="store.application.addresses[0].state" autocomplete="address-level1" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.municipality')" :error="fieldError('addresses.0.municipality')">
          <el-input id="addresses-0-municipality" v-model="store.application.addresses[0].municipality" autocomplete="address-level2" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.colonia')" :error="fieldError('addresses.0.colonia')">
          <el-input id="addresses-0-colonia" v-model="store.application.addresses[0].colonia" autocomplete="address-level3" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.street')" :error="fieldError('addresses.0.street')">
          <el-input id="addresses-0-street" v-model="store.application.addresses[0].street" autocomplete="street-address" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.exterior')" :error="fieldError('addresses.0.numExterior')">
          <el-input id="addresses-0-numExterior" v-model="store.application.addresses[0].numExterior" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.postalCode')" :error="fieldError('addresses.0.postalCode')">
          <el-input id="addresses-0-postalCode" v-model="store.application.addresses[0].postalCode" inputmode="numeric" maxlength="5" autocomplete="postal-code" />
        </el-form-item>
      </div>

      <div v-show="store.activeSection === 'CONTACTS'" role="tabpanel" class="application-form__grid">
        <el-form-item :label="t('shop.installment.form.contactName')" :error="fieldError('contacts.0.firstName')">
          <el-input id="contacts-0-firstName" v-model="store.application.contacts[0].firstName" autocomplete="off" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.contactRelationship')" :error="fieldError('contacts.0.relationship')">
          <el-input id="contacts-0-relationship" v-model="store.application.contacts[0].relationship" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.contactMobile')" :error="fieldError('contacts.0.mobile')">
          <el-input id="contacts-0-mobile" v-model="store.application.contacts[0].mobile" type="tel" placeholder="+52" />
        </el-form-item>
        <el-form-item class="application-form__checkbox" :error="fieldError('contacts.0.informed')">
          <el-checkbox id="contacts-0-informed" v-model="store.application.contacts[0].informed" class="shop-tap">
            {{ t('shop.installment.form.contactInformed') }}
          </el-checkbox>
        </el-form-item>
      </div>

      <div v-show="store.activeSection === 'EMPLOYMENT'" role="tabpanel" class="application-form__grid">
        <el-form-item :label="t('shop.installment.form.employmentType')" :error="fieldError('employments.0.employmentType')">
          <el-select id="employments-0-employmentType" v-model="store.application.employments[0].employmentType" popper-class="shop-select-popper">
            <el-option v-for="item in employmentTypes" :key="item" :label="t(`shop.installment.form.${item}`)" :value="item === 'independent' ? 'independiente' : item === 'retired' ? 'jubilado' : item" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.occupation')" :error="fieldError('employments.0.occupation')">
          <el-input id="employments-0-occupation" v-model="store.application.employments[0].occupation" autocomplete="organization-title" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.monthlyIncome')" :error="fieldError('finances.0.amount')">
          <el-input-number id="finances-0-amount" v-model="store.application.finances[0].amount" :min="0" :precision="2" :controls="false" />
        </el-form-item>
      </div>

      <div v-show="store.activeSection === 'BANK'" role="tabpanel" class="application-form__grid">
        <el-form-item :label="t('shop.installment.form.clabe')" :error="fieldError('banks.0.clabe')">
          <el-input id="banks-0-clabe" v-model="store.application.banks[0].clabe" inputmode="numeric" maxlength="18" autocomplete="off" />
        </el-form-item>
        <el-form-item :label="t('shop.installment.form.bankCode')" :error="fieldError('banks.0.bankCode')">
          <el-input id="banks-0-bankCode" v-model="store.application.banks[0].bankCode" autocomplete="off" />
        </el-form-item>
      </div>

      <div v-show="store.activeSection === 'DOCUMENTS'" role="tabpanel" class="application-form__documents">
        <DocumentUpload doc-type="INE_FRONT" :label="t('shop.installment.form.ineFront')" :server-error="store.fieldErrors['documents.INE_FRONT']" />
        <DocumentUpload doc-type="INE_BACK" :label="t('shop.installment.form.ineBack')" :server-error="store.fieldErrors['documents.INE_BACK']" />
      </div>

      <div v-show="store.activeSection === 'CONSENTS'" role="tabpanel" class="application-form__consents">
        <h3>{{ t('shop.installment.consent.title') }}</h3>
        <el-checkbox id="consents-0" :model-value="hasConsent('PRIVACY_NOTICE')" class="shop-tap" :disabled="store.saving" @change="value => setConsent('PRIVACY_NOTICE', !!value)">
          {{ t('shop.installment.consent.privacy') }}
        </el-checkbox>
        <el-checkbox :model-value="hasConsent('BIOMETRIC')" class="shop-tap" :disabled="store.saving" @change="value => setConsent('BIOMETRIC', !!value)">
          {{ t('shop.installment.consent.biometric') }}
        </el-checkbox>
        <el-checkbox id="consents-behavior" :model-value="hasConsent('BEHAVIOR_EVENT')" class="shop-tap" :disabled="store.saving" @change="value => setConsent('BEHAVIOR_EVENT', !!value)">
          {{ t('shop.installment.consent.behaviorEvent') }}
        </el-checkbox>
        <p v-if="store.fieldErrors['consents.0']" class="application-form__error" role="alert">{{ fieldError('consents.0') }}</p>
      </div>
    </el-form>

    <div class="application-form__actions">
      <el-button v-if="sectionIndex > 0" class="shop-tap" plain :disabled="store.saving || store.submitting" @click="previousSection">
        {{ t('shop.installment.previous') }}
      </el-button>
      <el-button class="shop-tap" plain :loading="store.saving" :disabled="store.submitting" @click="saveDraft">{{ t('shop.installment.saveDraft') }}</el-button>
      <el-button v-if="sectionIndex < sections.length - 1" class="shop-btn-buy shop-tap" :disabled="store.saving || store.submitting" @click="nextSection">
        {{ t('shop.installment.next') }}
      </el-button>
      <el-button v-else class="shop-btn-buy shop-tap" type="primary" :loading="store.submitting" :disabled="store.saving || store.draftConflict" @click="submitApplication">
        {{ t('shop.installment.submit') }}
      </el-button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus/es';
import DocumentUpload from './DocumentUpload.vue';
import { useInstallmentStore } from '@/shop/store/installment';
import { fieldCodeFromTarget } from '@/shop/utils/behaviorTracker';
import type { InstallmentDraftSection } from '@/shop/installment/types';

const { t, te } = useI18n();
const store = useInstallmentStore();
const sections: InstallmentDraftSection[] = ['PERSONAL', 'ADDRESS', 'EMPLOYMENT', 'CONTACTS', 'BANK', 'DOCUMENTS', 'CONSENTS'];
const employmentTypes = ['formal', 'informal', 'independent', 'retired'];
const sectionIndex = computed(() => sections.indexOf(store.activeSection));

function errorText(code: string): string {
  const key = `shop.installment.errors.${code}`;
  return te(key) ? t(key) : t('shop.installment.errors.REQUEST_FAILED');
}

function fieldError(field: string): string | undefined {
  const code = store.fieldErrors[field];
  return code ? errorText(code) : undefined;
}

function fieldId(field: string): string {
  return field.replace(/\./g, '-').replace(/[[\]]/g, '');
}

function hasConsent(type: string): boolean {
  return store.application.consents.some(item => item.consentType === type && item.noticeVersion && item.consentTime);
}

async function setConsent(type: string, granted: boolean) {
  if (granted) await store.grantConsent(type, '1.0');
  else await store.revokeConsent(type);
}

function onFieldChange(event: Event) {
  const fieldCode = fieldCodeFromTarget(event.target);
  if (fieldCode) store.trackBehaviorFieldChange(fieldCode);
}

function onClipboard() {
  store.trackBehaviorCopyPaste();
}

async function focusFirstError() {
  await nextTick();
  const field = store.lastErrorField;
  if (!field) return;
  const section: InstallmentDraftSection = field.startsWith('addresses')
    ? 'ADDRESS'
    : field.startsWith('documents')
      ? 'DOCUMENTS'
      : field.startsWith('contacts')
        ? 'CONTACTS'
        : field.startsWith('banks')
          ? 'BANK'
          : field.startsWith('consents')
            ? 'CONSENTS'
            : field.startsWith('employments') || field.startsWith('finances')
              ? 'EMPLOYMENT'
              : 'PERSONAL';
  store.setActiveSection(section);
  await nextTick();
  const target = document.getElementById(fieldId(field));
  target?.focus();
  target?.scrollIntoView({ block: 'center', behavior: 'smooth' });
}

async function saveDraft() {
  if (await store.saveSection()) ElMessage.success(t('shop.installment.saved'));
  else await focusFirstError();
}

async function nextSection() {
  if (await store.saveSection()) store.setActiveSection(sections[Math.min(sectionIndex.value + 1, sections.length - 1)]);
}

function previousSection() {
  store.setActiveSection(sections[Math.max(0, sectionIndex.value - 1)]);
}

async function recoverDraft() {
  await store.recoverDraft();
}

async function submitApplication() {
  await store.submitApplication();
  if (store.errorCode) await focusFirstError();
}

onMounted(() => store.startBehaviorTracking());
watch(() => store.lastErrorField, focusFirstError);
</script>

<style lang="scss" scoped>
.application-form {
  box-sizing: border-box;
  width: 100%;
  padding: 16px;

  h2 {
    margin: 0 0 14px;
    font-size: 20px;
  }

  &__alert,
  &__recover {
    margin-bottom: 12px;
  }

  &__sections {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 6px;
    margin-bottom: 18px;

    button {
      min-width: 0;
      padding: 6px;
      border: 1px solid var(--shop-color-border);
      border-radius: 8px;
      background: white;
      color: var(--shop-color-text);

      &.is-active {
        border-color: var(--shop-color-brand);
        color: var(--shop-color-brand);
        font-weight: 700;
      }
    }
  }

  &__grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    column-gap: 16px;
  }

  &__wide,
  :deep(.el-select),
  :deep(.el-input-number) {
    width: 100%;
  }

  &__subheading,
  &__checkbox {
    grid-column: 1 / -1;
  }

  &__subheading {
    margin: 4px 0 12px;
    font-size: 17px;
  }

  &__documents {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px;
  }

  &__consents {
    .el-checkbox {
      display: flex;
      height: auto;
      min-height: 44px;
      white-space: normal;
    }
  }

  &__error {
    color: var(--shop-color-promo);
  }

  &__actions {
    display: flex;
    justify-content: flex-end;
    gap: 8px;
    flex-wrap: wrap;
    margin-top: 16px;

    .el-button {
      margin-left: 0;
    }
  }

  @media (max-width: 600px) {
    padding: 14px 12px;

    &__sections {
      grid-template-columns: repeat(2, minmax(0, 1fr));
    }

    &__grid,
    &__documents {
      grid-template-columns: minmax(0, 1fr);
    }

    &__actions .el-button {
      flex: 1 1 44%;
      margin: 0;
    }
  }
}
</style>
