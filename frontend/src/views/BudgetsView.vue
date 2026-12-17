<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { Doughnut } from 'vue-chartjs'
import { budgetsApi, categoriesApi } from '../api'
import { useSession } from '../composables/session'
import { useLiveRefresh } from '../composables/live'
import { toast, toastError, confirm } from '../composables/ui'
import MonthPicker from '../components/MonthPicker.vue'
import { money, budgetColor, monthName } from '../utils'

const { session, currency } = useSession()
const now = new Date()
const year = ref(now.getFullYear())
const month = ref(now.getMonth() + 1)
const status = ref([])
const categories = ref([])
const loading = ref(false)
const dialog = ref(false)
const saving = ref(false)
const copying = ref(false)
const editId = ref(null)
const formRef = ref(null)
const form = reactive({ categoryId: null, limitAmount: null })
const required = (v) => (v !== null && v !== '') || 'Camp obligatoriu'
const positive = (v) => Number(v) > 0 || 'Limita trebuie sa fie pozitiva'

const totals = computed(() => {
  const limit = status.value.reduce((s, b) => s + Number(b.limitAmount), 0)
  const spent = status.value.reduce((s, b) => s + Number(b.spent), 0)
  return { limit, spent, percent: limit ? (spent / limit) * 100 : 0 }
})
const freeCategories = computed(() => categories.value.filter(
  (c) => c.type === 'EXPENSE' && (c.id === form.categoryId || !status.value.some((b) => b.categoryId === c.id)),
))
const chart = computed(() => ({
  labels: status.value.map((b) => b.categoryName),
  datasets: [{ data: status.value.map((b) => b.spent), backgroundColor: status.value.map((b) => b.categoryColor) }],
}))
const chartOptions = { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'right' } } }
const previous = computed(() => {
  const d = new Date(year.value, month.value - 2, 1)
  return { year: d.getFullYear(), month: d.getMonth() + 1 }
})

async function load() {
  loading.value = true
  try {
    status.value = await budgetsApi.status(session.userId, year.value, month.value)
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

function openDialog(b = null) {
  editId.value = b?.budgetId ?? null
  Object.assign(form, { categoryId: b?.categoryId ?? null, limitAmount: b?.limitAmount ?? null })
  dialog.value = true
}

async function save() {
  if (!(await formRef.value.validate()).valid) return
  saving.value = true
  try {
    const body = { userId: session.userId, categoryId: form.categoryId, limitAmount: Number(form.limitAmount), year: year.value, month: month.value }
    if (editId.value) await budgetsApi.update(editId.value, body)
    else await budgetsApi.create(body)
    toast('Bugetul a fost salvat')
    dialog.value = false
    load()
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}

async function remove(b) {
  if (!(await confirm(`Stergi bugetul pentru ${b.categoryName}?`))) return
  try {
    await budgetsApi.remove(b.budgetId)
    toast('Bugetul a fost sters')
    load()
  } catch (e) {
    toastError(e)
  }
}

async function copyPrevious() {
  copying.value = true
  try {
    const created = await budgetsApi.copy({
      userId: session.userId, fromYear: previous.value.year, fromMonth: previous.value.month,
      toYear: year.value, toMonth: month.value,
    })
    toast(created.length ? `Am copiat ${created.length} bugete din ${monthName(previous.value.month)}` : 'Nu era nimic nou de copiat', created.length ? 'success' : 'info')
    load()
  } catch (e) {
    toastError(e)
  } finally {
    copying.value = false
  }
}

watch([year, month], load)
useLiveRefresh(load)
onMounted(async () => {
  try {
    categories.value = await categoriesApi.list({ userId: session.userId, type: 'EXPENSE' })
  } catch (e) {
    toastError(e)
  }
  load()
})
</script>

<template>
  <div class="d-flex align-center flex-wrap ga-2 mb-4">
    <h2 class="page-title">Bugete</h2>
    <MonthPicker v-model:year="year" v-model:month="month" class="ml-4" />
    <v-spacer />
    <v-btn variant="tonal" prepend-icon="mdi-content-copy" :loading="copying" @click="copyPrevious">
      Copiaza din {{ monthName(previous.month) }}
    </v-btn>
    <v-btn color="primary" prepend-icon="mdi-plus" @click="openDialog()">Buget nou</v-btn>
  </div>

  <v-progress-linear v-if="loading" indeterminate color="primary" />

  <v-row>
    <v-col cols="12" md="7">
      <v-card>
        <v-card-text>
          <div class="d-flex justify-space-between mb-1">
            <span class="font-weight-medium">Total cheltuit din bugete</span>
            <span>{{ money(totals.spent, currency) }} / {{ money(totals.limit, currency) }}</span>
          </div>
          <v-progress-linear :model-value="Math.min(totals.percent, 100)" height="12" rounded
                             :color="totals.percent >= 100 ? 'error' : totals.percent >= 80 ? 'warning' : 'primary'" />
        </v-card-text>
        <v-divider />
        <v-list lines="two">
          <v-list-item v-for="b in status" :key="b.budgetId">
            <template #prepend><span class="color-dot" :style="{ background: b.categoryColor }" /></template>
            <v-list-item-title class="d-flex justify-space-between">
              <span>{{ b.categoryName }}
                <v-chip v-if="b.state !== 'OK'" size="x-small" :color="budgetColor(b.state)" class="ml-1">
                  {{ b.state === 'EXCEEDED' ? 'depasit' : 'peste 80%' }}
                </v-chip>
              </span>
              <span class="text-body-2">{{ money(b.spent, currency) }} / {{ money(b.limitAmount, currency) }}</span>
            </v-list-item-title>
            <v-progress-linear :model-value="Math.min(b.percentUsed, 100)" :color="budgetColor(b.state)" height="8" rounded class="my-1" />
            <v-list-item-subtitle>
              {{ Math.round(b.percentUsed) }}% folosit ·
              {{ b.remaining >= 0 ? `mai ai ${money(b.remaining, currency)}` : `depasit cu ${money(-b.remaining, currency)}` }}
            </v-list-item-subtitle>
            <template #append>
              <v-btn icon="mdi-pencil" size="small" variant="text" @click="openDialog(b)" />
              <v-btn icon="mdi-delete" size="small" variant="text" color="error" @click="remove(b)" />
            </template>
          </v-list-item>
          <v-list-item v-if="!status.length && !loading" subtitle="Nu ai bugete pentru aceasta luna. Adauga unul sau copiaza-le din luna trecuta." />
        </v-list>
      </v-card>
    </v-col>
    <v-col cols="12" md="5">
      <v-card title="Unde s-au dus banii" prepend-icon="mdi-chart-donut">
        <v-card-text style="height: 320px">
          <Doughnut v-if="totals.spent > 0" :data="chart" :options="chartOptions" />
          <div v-else class="text-medium-emphasis">Nicio cheltuiala inca pe categoriile cu buget.</div>
        </v-card-text>
      </v-card>
    </v-col>
  </v-row>

  <v-dialog v-model="dialog" max-width="420">
    <v-card :title="`${editId ? 'Editeaza bugetul' : 'Buget nou'} · ${monthName(month)} ${year}`">
      <v-card-text>
        <v-form ref="formRef" @submit.prevent="save">
          <v-select v-model="form.categoryId" :items="freeCategories" item-title="name" item-value="id"
                    label="Categorie" :rules="[required]" :disabled="!!editId" />
          <v-text-field v-model="form.limitAmount" label="Limita lunara" type="number" step="0.01" :rules="[required, positive]" />
          <div class="text-caption text-medium-emphasis">Primesti o notificare live cand treci de 80% si de 100% din limita.</div>
        </v-form>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn @click="dialog = false">Anuleaza</v-btn>
        <v-btn color="primary" variant="flat" :loading="saving" @click="save">Salveaza</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>
