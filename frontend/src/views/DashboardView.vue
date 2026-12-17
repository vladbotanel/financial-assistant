<script setup>
import { ref, computed, onMounted } from 'vue'
import { Bar } from 'vue-chartjs'
import { reportsApi } from '../api'
import { useSession } from '../composables/session'
import { useLiveRefresh } from '../composables/live'
import { toastError } from '../composables/ui'
import StatCard from '../components/StatCard.vue'
import TransactionDialog from '../components/TransactionDialog.vue'
import { money, date, monthName, budgetColor, ACCOUNT_TYPES, label } from '../utils'

const { session } = useSession()
const d = ref(null)
const trend = ref([])
const loading = ref(true)
const addOpen = ref(false)

const cur = computed(() => d.value?.currency || 'RON')

async function load() {
  try {
    ;[d.value, trend.value] = await Promise.all([
      reportsApi.dashboard(session.userId),
      reportsApi.trend(session.userId, 6),
    ])
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

const trendChart = computed(() => ({
  labels: trend.value.map((p) => monthName(p.month).slice(0, 3) + ' ' + String(p.year).slice(2)),
  datasets: [
    { label: 'Venituri', data: trend.value.map((p) => p.income), backgroundColor: '#43A047', borderRadius: 4 },
    { label: 'Cheltuieli', data: trend.value.map((p) => p.expense), backgroundColor: '#E53935', borderRadius: 4 },
  ],
}))
const chartOptions = { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'bottom' } } }

const accountIcon = (type) => ACCOUNT_TYPES.find((t) => t.value === type)?.icon

useLiveRefresh(load)
onMounted(load)
</script>

<template>
  <v-progress-linear v-if="loading" indeterminate color="primary" />
  <div v-else-if="d">
    <div class="d-flex align-center mb-4">
      <h2 class="page-title">Salut, {{ d.fullName }}!</h2>
      <v-spacer />
      <v-btn color="primary" prepend-icon="mdi-plus" @click="addOpen = true">Adauga tranzactie</v-btn>
    </div>

    <v-row>
      <v-col cols="12" sm="6" lg="3">
        <StatCard title="Sold total" :value="money(d.totalBalance, cur)" icon="mdi-wallet" />
      </v-col>
      <v-col cols="12" sm="6" lg="3">
        <StatCard title="Venituri luna aceasta" :value="money(d.monthIncome, cur)" icon="mdi-arrow-down-bold" color="success" />
      </v-col>
      <v-col cols="12" sm="6" lg="3">
        <StatCard title="Cheltuieli luna aceasta" :value="money(d.monthExpense, cur)" icon="mdi-arrow-up-bold" color="error" />
      </v-col>
      <v-col cols="12" sm="6" lg="3">
        <StatCard title="Bilant lunar" :value="money(d.monthNet, cur)" icon="mdi-scale-balance"
                  :color="d.monthNet >= 0 ? 'success' : 'error'"
                  :subtitle="`${d.budgetsInWarning} bugete aproape de limita · ${d.budgetsExceeded} depasite`" />
      </v-col>
    </v-row>

    <v-row>
      <v-col cols="12" md="4">
        <v-card title="Conturi" prepend-icon="mdi-bank" class="h-100">
          <v-list density="compact">
            <v-list-item v-for="a in d.accounts" :key="a.id" :prepend-icon="accountIcon(a.type)" :title="a.name"
                         :subtitle="label(ACCOUNT_TYPES, a.type)">
              <template #append>
                <span :class="a.balance < 0 ? 'money-neg' : ''" class="font-weight-medium">{{ money(a.balance, a.currency) }}</span>
              </template>
            </v-list-item>
          </v-list>
        </v-card>
      </v-col>
      <v-col cols="12" md="8">
        <v-card title="Venituri si cheltuieli (ultimele 6 luni)" prepend-icon="mdi-chart-bar" class="h-100">
          <v-card-text style="height: 280px">
            <Bar :data="trendChart" :options="chartOptions" />
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>

    <v-row>
      <v-col cols="12" md="6">
        <v-card title="Bugete luna aceasta" prepend-icon="mdi-chart-donut" class="h-100">
          <template #append><v-btn variant="text" to="/bugete">Toate</v-btn></template>
          <v-card-text>
            <div v-if="!d.budgets.length" class="text-medium-emphasis">Nu ai bugete pentru luna aceasta.</div>
            <div v-for="b in d.budgets" :key="b.budgetId" class="mb-3">
              <div class="d-flex justify-space-between text-body-2 mb-1">
                <span><span class="color-dot" :style="{ background: b.categoryColor }" />{{ b.categoryName }}</span>
                <span>{{ money(b.spent, cur) }} / {{ money(b.limitAmount, cur) }}</span>
              </div>
              <v-progress-linear :model-value="Math.min(b.percentUsed, 100)" :color="budgetColor(b.state)" height="8" rounded />
            </div>
          </v-card-text>
        </v-card>
      </v-col>
      <v-col cols="12" md="6">
        <v-card title="Plati in urmatoarele zile" prepend-icon="mdi-calendar-clock" class="mb-4">
          <v-list density="compact">
            <v-list-item v-for="p in d.upcomingPayments" :key="p.id" :title="p.name"
                         :subtitle="`${date(p.nextDueDate)} · din ${p.accountName}`">
              <template #append><span class="money-neg">-{{ money(p.amount, cur) }}</span></template>
            </v-list-item>
            <v-list-item v-if="!d.upcomingPayments.length" subtitle="Nicio plata programata in curand." />
          </v-list>
        </v-card>
        <v-card title="Obiective active" prepend-icon="mdi-flag-checkered">
          <v-card-text>
            <div v-for="g in d.activeGoals" :key="g.id" class="mb-3">
              <div class="d-flex justify-space-between text-body-2 mb-1">
                <span>{{ g.name }}</span>
                <span>{{ Math.round(g.percentComplete) }}%</span>
              </div>
              <v-progress-linear :model-value="g.percentComplete" color="secondary" height="8" rounded />
            </div>
            <div v-if="!d.activeGoals.length" class="text-medium-emphasis">Niciun obiectiv activ.</div>
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>

    <v-card title="Tranzactii recente" prepend-icon="mdi-history" class="mt-4">
      <template #append><v-btn variant="text" to="/tranzactii">Toate</v-btn></template>
      <v-table density="compact">
        <tbody>
          <tr v-for="t in d.recentTransactions" :key="t.id">
            <td style="width: 110px">{{ date(t.date) }}</td>
            <td>{{ t.description || '—' }}</td>
            <td>
              <v-chip v-if="t.categoryName" size="small" :color="t.categoryColor" variant="tonal">{{ t.categoryName }}</v-chip>
              <v-icon v-if="t.aiCategorized" size="small" color="secondary" class="ml-1" title="Categorie aleasa de AI">mdi-robot</v-icon>
            </td>
            <td class="text-medium-emphasis">{{ t.accountName }}</td>
            <td class="text-right font-weight-medium" :class="t.type === 'INCOME' ? 'money-pos' : 'money-neg'">
              {{ t.type === 'INCOME' ? '+' : '-' }}{{ money(t.amount, cur) }}
            </td>
          </tr>
        </tbody>
      </v-table>
    </v-card>

    <TransactionDialog v-model="addOpen" @saved="load" />
  </div>
</template>
