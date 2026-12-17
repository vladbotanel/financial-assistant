<script setup>
import { computed } from 'vue'
import { monthName } from '../utils'

const year = defineModel('year', { type: Number, required: true })
const month = defineModel('month', { type: Number, required: true })

const label = computed(() => `${monthName(month.value)} ${year.value}`)

function shift(delta) {
  const d = new Date(year.value, month.value - 1 + delta, 1)
  year.value = d.getFullYear()
  month.value = d.getMonth() + 1
}
</script>

<template>
  <div class="d-flex align-center">
    <v-btn icon="mdi-chevron-left" variant="text" size="small" @click="shift(-1)" />
    <div class="text-subtitle-1 font-weight-medium text-center" style="min-width: 150px">{{ label }}</div>
    <v-btn icon="mdi-chevron-right" variant="text" size="small" @click="shift(1)" />
  </div>
</template>
