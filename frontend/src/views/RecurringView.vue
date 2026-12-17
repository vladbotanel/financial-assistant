<script setup>
import { ref, reactive, onMounted } from 'vue'
import { recurringApi, accountsApi, categoriesApi } from '../api'
import { useSession } from '../composables/session'
import { useLiveRefresh } from '../composables/live'
import { toast, toastError, confirm } from '../composables/ui'
import { money, date, today, FREQUENCIES, label } from '../utils'

const { session, currency } = useSession()
const payments = ref([])
const upcoming = ref([])
const accounts = ref([])
const categories = ref([])
const loading = ref(true)
const dialog = ref(false)
const saving = ref(false)
const formRef = ref(null)
const form = reactive({})
const processDate = ref(today())
const processing = ref(false)
const result = ref(null)
const required = (v) => (v !== null && v !== '' && v !== undefined) || 'Camp obligatoriu'
const positive = (v) => Number(v) > 0 || 'Suma trebuie sa fie pozitiva'

const headers = [
  { title: 'Nume', key: 'name' },
  { title: 'Suma', key: 'amount', align: 'end' },
  { title: 'Frecventa', key: 'frequency' },
  { title: 'Urmatoarea plata', key: 'nextDueDate' },
  { title: 'Cont', key: 'accountName' },
  { title: 'Categorie', key: 'categoryName' },
  { title: 'Activa', key: 'active' },
  { title: '', key: 'actions', sortable: false, align: 'end' },
]

async function load() {
  try {
    ;[payments.value, upcoming.value] = await Promise.all([
      recurringApi.list({ userId: session.userId }),
      recurringApi.upcoming(session.userId, 30),
    ])
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

function openDialog(p = null) {
  Object.assign(form, {
    id: p?.id ?? null, name: p?.name ?? '', amount: p?.amount ?? null, frequency: p?.frequency ?? 'MONTHLY',
    nextDueDate: p?.nextDueDate ?? today(), accountId: p?.accountId ?? accounts.value[0]?.id ?? null,
    categoryId: p?.categoryId ?? null, active: p?.active ?? true,
  })
  dialog.value = true
}

async function save() {
  if (!(await formRef.value.validate()).valid) return
  saving.value = true
  try {
    const { id, ...rest } = form
    const body = { ...rest, userId: session.userId, amount: Number(form.amount) }
    if (id) await recurringApi.update(id, body)
    else await recurringApi.create(body)
    toast('Plata recurenta a fost salvata')
    dialog.value = false
    load()
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}

async function toggleActive(p) {
  try {
    await recurringApi.update(p.id, { ...p, userId: session.userId, active: !p.active })
    load()
  } catch (e) {
    toastError(e)
  }
}

async function remove(p) {
  if (!(await confirm(`Stergi plata "${p.name}"?`, 'Tranzactiile deja create raman, doar nu mai sunt legate de aceasta plata.'))) return
  try {
    await recurringApi.remove(p.id)
    toast('Plata recurenta a fost stearsa')
    load()
  } catch (e) {
    toastError(e)
  }
}

/** Ruleaza manual ce face si job-ul zilnic de pe server: inregistreaza platile scadente si trimite reminder-e. */
async function processDue() {
  processing.value = true
  try {
    result.value = await recurringApi.process(processDate.value)
    load()
  } catch (e) {
    toastError(e)
  } finally {
    processing.value = false
  }
}

useLiveRefresh(load)
onMounted(async () => {
  try {
    ;[accounts.value, categories.value] = await Promise.all([
      accountsApi.list({ userId: session.userId }),
      categoriesApi.list({ userId: session.userId, type: 'EXPENSE' }),
    ])
  } catch (e) {
    toastError(e)
  }
  load()
})
</script>

<template>
  <div class="d-flex align-center mb-4">
    <h2 class="page-title">Plati recurente</h2>
    <v-spacer />
    <v-btn color="primary" prepend-icon="mdi-plus" @click="openDialog()">Plata noua</v-btn>
  </div>

  <v-row>
    <v-col cols="12" lg="8">
      <v-card>
        <v-data-table :headers="headers" :items="payments" :loading="loading" density="comfortable"
                      no-data-text="Nu ai plati recurente (abonamente, chirie, facturi...)">
          <template #item.amount="{ item }"><b>{{ money(item.amount, currency) }}</b></template>
          <template #item.frequency="{ item }">{{ label(FREQUENCIES, item.frequency) }}</template>
          <template #item.nextDueDate="{ item }">{{ date(item.nextDueDate) }}</template>
          <template #item.active="{ item }">
            <v-switch :model-value="item.active" color="primary" density="compact" hide-details @update:model-value="toggleActive(item)" />
          </template>
          <template #item.actions="{ item }">
            <div class="text-no-wrap">
              <v-btn icon="mdi-pencil" size="small" variant="text" @click="openDialog(item)" />
              <v-btn icon="mdi-delete" size="small" variant="text" color="error" @click="remove(item)" />
            </div>
          </template>
        </v-data-table>
      </v-card>
    </v-col>
    <v-col cols="12" lg="4">
      <v-card title="Procesare plati scadente" prepend-icon="mdi-cog-sync" class="mb-4">
        <v-card-text>
          <p class="text-body-2 mb-3">
            Serverul face asta automat in fiecare zi la ora 8. De aici o poti rula manual, si pentru o data din viitor
            (de exemplu ca sa vezi ce se intampla luna viitoare).
          </p>
          <v-text-field v-model="processDate" type="date" label="Proceseaza tot ce e scadent pana la" />
          <v-btn block color="secondary" :loading="processing" prepend-icon="mdi-play" @click="processDue">Proceseaza acum</v-btn>
          <v-alert v-if="result" class="mt-3" variant="tonal" :type="result.failed ? 'warning' : 'success'" density="compact">
            Procesate: <b>{{ result.processed }}</b> · Esuate (fonduri insuficiente): <b>{{ result.failed }}</b> ·
            Reminder-e trimise: <b>{{ result.remindersSent }}</b>
          </v-alert>
        </v-card-text>
      </v-card>
      <v-card title="Urmatoarele 30 de zile" prepend-icon="mdi-calendar-clock">
        <v-list density="compact">
          <v-list-item v-for="p in upcoming" :key="p.id" :title="p.name" :subtitle="date(p.nextDueDate)">
            <template #append>{{ money(p.amount, currency) }}</template>
          </v-list-item>
          <v-list-item v-if="!upcoming.length" subtitle="Nimic programat." />
        </v-list>
      </v-card>
    </v-col>
  </v-row>

  <v-dialog v-model="dialog" max-width="520">
    <v-card :title="form.id ? 'Editeaza plata recurenta' : 'Plata recurenta noua'">
      <v-card-text>
        <v-form ref="formRef" @submit.prevent="save">
          <v-text-field v-model="form.name" label="Nume (ex: Netflix, Chirie)" :rules="[required]" />
          <v-row dense>
            <v-col cols="6"><v-text-field v-model="form.amount" label="Suma" type="number" step="0.01" :rules="[required, positive]" /></v-col>
            <v-col cols="6"><v-select v-model="form.frequency" :items="FREQUENCIES" label="Frecventa" /></v-col>
          </v-row>
          <v-text-field v-model="form.nextDueDate" label="Urmatoarea scadenta" type="date" :rules="[required]" />
          <v-select v-model="form.accountId" :items="accounts" item-title="name" item-value="id" label="Din contul" :rules="[required]" />
          <v-select v-model="form.categoryId" :items="categories" item-title="name" item-value="id" label="Categorie" :rules="[required]" />
          <v-switch v-model="form.active" label="Activa" color="primary" hide-details />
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
