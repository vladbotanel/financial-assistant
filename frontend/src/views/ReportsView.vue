<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { Doughnut, Bar, Line } from 'vue-chartjs'
import { reportsApi } from '../api'
import { useSession } from '../composables/session'
import { toastError } from '../composables/ui'
import MonthPicker from '../components/MonthPicker.vue'
import StatCard from '../components/StatCard.vue'
import { money, date, monthName, plural } from '../utils'

const { session } = useSession()
const now = new Date()
const year = ref(now.getFullYear())
const month = ref(now.getMonth() + 1)
const report = ref(null)
const trend = ref([])
const trendMonths = ref(12)
const balance = ref([])
const loading = ref(false)

const cur = computed(() => report.value?.currency || 'RON')

async function loadMonthly() {
  loading.value = true
  try {
    report.value = await reportsApi.monthly(session.userId, year.value, month.value)
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

async function loadTrend() {
  try {
    trend.value = await reportsApi.trend(session.userId, trendMonths.value)
  } catch (e) {
    toastError(e)
  }
}

async function loadBalance() {
  const from = new Date()
  from.setDate(from.getDate() - 90)
  try {
    balance.value = await reportsApi.balanceHistory(session.userId, from.toISOString().slice(0, 10))
  } catch (e) {
    toastError(e)
  }
}

const doughnut = computed(() => ({
  labels: report.value?.expensesByCategory.map((c) => c.categoryName) ?? [],
  datasets: [{
    data: report.value?.expensesByCategory.map((c) => c.total) ?? [],
    backgroundColor: report.value?.expensesByCategory.map((c) => c.color) ?? [],
  }],
}))
const trendChart = computed(() => ({
  labels: trend.value.map((p) => `${monthName(p.month).slice(0, 3)} ${String(p.year).slice(2)}`),
  datasets: [
    { type: 'line', label: 'Bilant', data: trend.value.map((p) => p.net), borderColor: '#1E6F5C', backgroundColor: '#1E6F5C', tension: 0.3 },
    { label: 'Venituri', data: trend.value.map((p) => p.income), backgroundColor: '#66BB6A', borderRadius: 4 },
    { label: 'Cheltuieli', data: trend.value.map((p) => p.expense), backgroundColor: '#EF5350', borderRadius: 4 },
  ],
}))
const balanceChart = computed(() => ({
  labels: balance.value.map((p) => date(p.date).slice(0, 5)),
  datasets: [{
    label: 'Sold total', data: balance.value.map((p) => p.balance), borderColor: '#289672',
    backgroundColor: 'rgba(40,150,114,0.15)', fill: true, pointRadius: 0, tension: 0.2,
  }],
}))
const opts = { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'bottom' } } }
const doughnutOpts = { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'right' } } }

watch([year, month], loadMonthly)
watch(trendMonths, loadTrend)
onMounted(() => {
  loadMonthly()
  loadTrend()
  loadBalance()
})
</script>

<template>
  <div class="d-flex align-center mb-4">
    <h2 class="page-title">Raport lunar</h2>
    <MonthPicker v-model:year="year" v-model:month="month" class="ml-4" />
  </div>
  <v-progress-linear v-if="loading" indeterminate color="primary" />

  <template v-if="report">
    <v-row>
      <v-col cols="12" sm="6" lg="3"><StatCard title="Venituri" :value="money(report.totalIncome, cur)" icon="mdi-arrow-down-bold" color="success" /></v-col>
      <v-col cols="12" sm="6" lg="3">
        <StatCard title="Cheltuieli" :value="money(report.totalExpense, cur)" icon="mdi-arrow-up-bold" color="error"
                  :subtitle="report.expenseChangePercent != null ? `${report.expenseChangePercent > 0 ? '+' : ''}${report.expenseChangePercent.toFixed(1)}% fata de luna trecuta` : 'fara date pentru luna trecuta'" />
      </v-col>
      <v-col cols="12" sm="6" lg="3"><StatCard title="Bilant" :value="money(report.net, cur)" icon="mdi-scale-balance" :color="report.net >= 0 ? 'success' : 'error'" /></v-col>
      <v-col cols="12" sm="6" lg="3"><StatCard title="Rata de economisire" :value="`${report.savingsRate.toFixed(1)}%`" icon="mdi-piggy-bank" color="secondary" subtitle="din venituri au ramas necheltuite" /></v-col>
    </v-row>

    <v-row>
      <v-col cols="12" md="6">
        <v-card title="Cheltuieli pe categorii" class="h-100">
          <v-card-text style="height: 300px">
            <Doughnut v-if="report.expensesByCategory.length" :data="doughnut" :options="doughnutOpts" />
            <div v-else class="text-medium-emphasis">Nicio cheltuiala in aceasta luna.</div>
          </v-card-text>
          <v-table density="compact">
            <tbody>
              <tr v-for="c in report.expensesByCategory" :key="c.categoryId ?? 'none'">
                <td><span class="color-dot" :style="{ background: c.color || '#9E9E9E' }" />{{ c.categoryName || 'Fara categorie' }}</td>
                <td class="text-medium-emphasis">{{ plural(c.count, 'tranzactie', 'tranzactii') }}</td>
                <td class="text-right">{{ money(c.total, cur) }}</td>
                <td class="text-right" style="width: 70px">{{ c.percent.toFixed(1) }}%</td>
              </tr>
            </tbody>
          </v-table>
        </v-card>
      </v-col>
      <v-col cols="12" md="6">
        <v-card title="Cele mai mari cheltuieli" class="mb-4">
          <v-list density="compact">
            <v-list-item v-for="t in report.largestExpenses" :key="t.id" :title="t.description || '—'"
                         :subtitle="`${date(t.date)} · ${t.categoryName || 'fara categorie'}`">
              <template #append><span class="money-neg font-weight-medium">-{{ money(t.amount, cur) }}</span></template>
            </v-list-item>
          </v-list>
        </v-card>
        <v-card title="Venituri pe categorii">
          <v-list density="compact">
            <v-list-item v-for="c in report.incomeByCategory" :key="c.categoryId ?? 'none'" :title="c.categoryName || 'Fara categorie'">
              <template #append><span class="money-pos">+{{ money(c.total, cur) }}</span></template>
            </v-list-item>
            <v-list-item v-if="!report.incomeByCategory.length" subtitle="Niciun venit in aceasta luna." />
          </v-list>
        </v-card>
      </v-col>
    </v-row>
  </template>

  <v-row class="mt-2">
    <v-col cols="12" lg="7">
      <v-card title="Evolutie lunara">
        <template #append>
          <v-btn-toggle v-model="trendMonths" density="compact" variant="outlined" color="primary" mandatory>
            <v-btn :value="6">6 luni</v-btn><v-btn :value="12">12 luni</v-btn>
          </v-btn-toggle>
        </template>
        <v-card-text style="height: 320px"><Bar :data="trendChart" :options="opts" /></v-card-text>
      </v-card>
    </v-col>
    <v-col cols="12" lg="5">
      <v-card title="Sold total in ultimele 90 de zile">
        <v-card-text style="height: 320px"><Line :data="balanceChart" :options="opts" /></v-card-text>
      </v-card>
    </v-col>
  </v-row>
</template>
