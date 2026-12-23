<template>
  <el-tag :type="creditStatusTone(value)" effect="light">{{ creditStatusLabel(value) }}</el-tag>
</template>

<script setup lang="ts">
import { creditStatusLabel, creditStatusTone } from '../creditBusiness';

defineProps<{ value?: string | null }>();
</script>
