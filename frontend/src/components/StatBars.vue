<script setup>
import { computed } from 'vue'

const props = defineProps({
  title: String,
  items: Array
})

const max = computed(() => Math.max(1, ...props.items.map((item) => item.value)))
</script>

<template>
  <div class="card">
    <h2>{{ title }}</h2>
    <div v-for="item in items" :key="item.label" class="bar-row">
      <span class="bar-label">{{ item.label }}</span>
      <div class="bar">
        <div class="bar-fill" :style="{ width: (item.value / max) * 100 + '%' }"></div>
      </div>
      <span class="bar-value">{{ item.value }}</span>
    </div>
  </div>
</template>
