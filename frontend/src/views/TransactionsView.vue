<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { transactionsApi, accountsApi, categoriesApi } from '../api'
import { useSession } from '../composables/session'
import { useLiveRefresh } from '../composables/live'
import { toast, toastError, confirm } from '../composables/ui'
import TransactionDialog from '../components/TransactionDialog.vue'
import { money, date, plural, TX_TYPES } from '../utils'

const { session, currency } = useSession()
const items = ref([])
const accounts = ref([])
const categories = ref([])
const loading = ref(false)
const dialogOpen = ref(false)
const editing = ref(null)
const aiRunning = ref(false)
const aiProgress = ref(0)

const emptyFilters = () => ({
  q: '', type: null, accountId: null, categoryId: null, from: null, to: null,
  minAmount: null, maxAmount: null, uncategorized: false,
})
const route = useRoute()
const filters = reactive({ ...emptyFilters(), accountId: route.query.accountId ? Number(route.query.accountId) : null })

const headers = [
  { title: 'Data', key: 'date', width: 110 },
  { title: 'Descriere', key: 'description' },
  { title: 'Categorie', key: 'categoryName' },
  { title: 'Cont', key: 'accountName' },
  { title: 'Suma', key: 'amount', align: 'end' },
  { title: '', key: 'actions', sortable: false, align: 'end', width: 100 },
]

const totals = computed(() => {
  const income = items.value.filter((t) => t.type === 'INCOME').reduce((s, t) => s + Number(t.amount), 0)
  const expense = items.value.filter((t) => t.type === 'EXPENSE').reduce((s, t) => s + Number(t.amount), 0)
  return { income, expense, net: income - expense }
})
const uncategorizedCount = computed(() => items.value.filter((t) => !t.categoryId).length)
const filterCategories = computed(() => categories.value.filter((c) => !filters.type || c.type === filters.type))

async function load() {
  loading.value = true
  try {
    items.value = await transactionsApi.list({
      userId: session.userId, ...filters, uncategorized: filters.uncategorized || null,
    })
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  Object.assign(filters, emptyFilters())
  load()
}

function openNew() {
  editing.value = null
  dialogOpen.value = true
}

function openEdit(t) {
  editing.value = t
  dialogOpen.value = true
}

async function remove(t) {
  if (!(await confirm('Stergi tranzactia?', `${t.description || 'Tranzactia'} (${money(t.amount, currency.value)}). Soldul contului va fi corectat.`))) return
  try {
    await transactionsApi.remove(t.id)
    toast('Tranzactia a fost stearsa')
    load()
  } catch (e) {
    toastError(e)
  }
}

/** Trece prin tranzactiile fara categorie si ii cere serverului (reguli + AI) sa le categorizeze. */
async function categorizeAll() {
  const targets = items.value.filter((t) => !t.categoryId && t.description)
  if (!targets.length) return
  aiRunning.value = true
  aiProgress.value = 0
  let done = 0
  for (const t of targets) {
    try {
      const updated = await transactionsApi.update(t.id, {
        accountId: t.accountId, categoryId: null, type: t.type, amount: t.amount,
        description: t.description, date: t.date, autoCategorize: true,
      })
      if (updated.categoryId) done++
    } catch (e) {
      toastError(e)
    }
    aiProgress.value += 100 / targets.length
  }
  aiRunning.value = false
  toast(`Am categorizat ${done} din ${plural(targets.length, 'tranzactie', 'tranzactii')}`)
  load()
}

useLiveRefresh(load)
onMounted(async () => {
  try {
    ;[accounts.value, categories.value] = await Promise.all([
      accountsApi.list({ userId: session.userId }),
      categoriesApi.list({ userId: session.userId }),
    ])
  } catch (e) {
    toastError(e)
  }
  load()
})
</script>

<template>
  <div class="d-flex align-center mb-4">
    <h2 class="page-title">Tranzactii</h2>
    <v-spacer />
    <v-btn v-if="uncategorizedCount" color="secondary" variant="tonal" prepend-icon="mdi-robot" class="mr-2"
           :loading="aiRunning" @click="categorizeAll">
      Categorizeaza cu AI ({{ uncategorizedCount }})
    </v-btn>
    <v-btn color="primary" prepend-icon="mdi-plus" @click="openNew">Tranzactie noua</v-btn>
  </div>

  <v-card class="mb-4">
    <v-card-text>
      <v-row dense>
        <v-col cols="12" md="4">
          <v-text-field v-model="filters.q" label="Cauta in descriere" prepend-inner-icon="mdi-magnify" clearable
                        hide-details @keyup.enter="load" />
        </v-col>
        <v-col cols="6" md="2">
          <v-select v-model="filters.type" :items="TX_TYPES" label="Tip" clearable hide-details />
        </v-col>
        <v-col cols="6" md="3">
          <v-select v-model="filters.accountId" :items="accounts" item-title="name" item-value="id" label="Cont"
                    clearable hide-details />
        </v-col>
        <v-col cols="12" md="3">
          <v-select v-model="filters.categoryId" :items="filterCategories" item-title="name" item-value="id"
                    label="Categorie" clearable hide-details :disabled="filters.uncategorized" />
        </v-col>
        <v-col cols="6" md="2">
          <v-text-field v-model="filters.from" type="date" label="De la" hide-details />
        </v-col>
        <v-col cols="6" md="2">
          <v-text-field v-model="filters.to" type="date" label="Pana la" hide-details />
        </v-col>
        <v-col cols="6" md="2">
          <v-text-field v-model="filters.minAmount" type="number" label="Suma minima" hide-details />
        </v-col>
        <v-col cols="6" md="2">
          <v-text-field v-model="filters.maxAmount" type="number" label="Suma maxima" hide-details />
        </v-col>
        <v-col cols="6" md="2" class="d-flex align-center">
          <v-switch v-model="filters.uncategorized" label="Fara categorie" color="primary" hide-details density="compact" />
        </v-col>
        <v-col cols="6" md="2" class="d-flex align-center justify-end ga-1">
          <v-btn variant="text" icon="mdi-filter-remove" title="Reseteaza filtrele" @click="resetFilters" />
          <v-btn color="primary" prepend-icon="mdi-filter" @click="load">Filtreaza</v-btn>
        </v-col>
      </v-row>
    </v-card-text>
  </v-card>

  <v-progress-linear v-if="aiRunning" :model-value="aiProgress" color="secondary" height="6" class="mb-2" />

  <v-card>
    <v-card-text class="d-flex flex-wrap ga-4 text-body-2">
      <span>{{ plural(items.length, 'tranzactie', 'tranzactii') }}</span>
      <span class="money-pos">Venituri: {{ money(totals.income, currency) }}</span>
      <span class="money-neg">Cheltuieli: {{ money(totals.expense, currency) }}</span>
      <span class="font-weight-medium">Bilant: {{ money(totals.net, currency) }}</span>
    </v-card-text>
    <v-data-table :headers="headers" :items="items" :loading="loading" density="comfortable" items-per-page="15"
                  :sort-by="[{ key: 'date', order: 'desc' }]" no-data-text="Nu exista tranzactii pentru filtrele alese">
      <template #item.date="{ item }">{{ date(item.date) }}</template>
      <template #item.description="{ item }">
        {{ item.description || '—' }}
        <v-icon v-if="item.recurringPaymentId" size="small" class="ml-1" title="Plata recurenta">mdi-calendar-sync</v-icon>
      </template>
      <template #item.categoryName="{ item }">
        <v-chip v-if="item.categoryName" size="small" :color="item.categoryColor" variant="tonal">{{ item.categoryName }}</v-chip>
        <span v-else class="text-medium-emphasis">fara categorie</span>
        <v-icon v-if="item.aiCategorized" size="small" color="secondary" class="ml-1" title="Categorie aleasa de AI">mdi-robot</v-icon>
      </template>
      <template #item.amount="{ item }">
        <span class="font-weight-medium" :class="item.type === 'INCOME' ? 'money-pos' : 'money-neg'">
          {{ item.type === 'INCOME' ? '+' : '-' }}{{ money(item.amount, currency) }}
        </span>
      </template>
      <template #item.actions="{ item }">
        <div class="text-no-wrap">
          <v-btn icon="mdi-pencil" size="small" variant="text" @click="openEdit(item)" />
          <v-btn icon="mdi-delete" size="small" variant="text" color="error" @click="remove(item)" />
        </div>
      </template>
    </v-data-table>
  </v-card>

  <TransactionDialog v-model="dialogOpen" :transaction="editing" @saved="load" />
</template>
