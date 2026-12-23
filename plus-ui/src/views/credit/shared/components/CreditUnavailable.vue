<template>
  <el-alert
    v-if="summary?.status === 'UNAVAILABLE'"
    class="credit-remote-unavailable"
    type="warning"
    :closable="false"
    show-icon
    :title="notice"
  />
  <el-alert
    v-else-if="summary?.status === 'NOT_FOUND'"
    class="credit-remote-missing"
    type="info"
    :closable="false"
    show-icon
    :title="notice"
  />
</template>

<script setup lang="ts">
import { computed } from 'vue';
import type { CreditRemoteSummaryVO } from '@/api/credit/common/types';
import { remoteSummaryNotice } from '../creditBusiness';

const props = defineProps<{ summary?: CreditRemoteSummaryVO | null }>();
const notice = computed(() => remoteSummaryNotice(props.summary));
</script>

<style scoped>
.credit-remote-unavailable,
.credit-remote-missing { margin-bottom: 10px; }
</style>
