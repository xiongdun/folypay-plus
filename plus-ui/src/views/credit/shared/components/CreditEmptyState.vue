<template>
  <el-empty :description="description || title || '暂无记录'" :image-size="64">
    <slot />
  </el-empty>
</template>

<script setup lang="ts">
defineProps<{
  title?: string;
  description?: string;
}>();
</script>
