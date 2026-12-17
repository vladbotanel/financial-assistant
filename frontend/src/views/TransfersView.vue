<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { transfersApi, accountsApi } from '../api'
import { useSession } from '../composables/session'
import { useLiveRefresh } from '../composables/live'
import { toast, toastError, confirm } from '../composables/ui'
import { money, date, today } from '../utils'

const { session, currency } = useSession()
const transfers = ref([])
const accounts = ref([])
const loading = ref(true)
const saving = ref(false)
const formRef = ref(null)
const form = reactive({ fromAccountId: null, toAccountId: null, amount: null, description: '', date: today() })
const required = (v) => (v !== null && v !== '' && v !== undefined) || 'Camp obligatoriu'
const positive = (v) => Number(v) > 0 || 'Suma trebuie sa fie pozitiva'
const different = (v) => v !== form.fromAccountId || 'Alege un cont diferit'

const fromAccount = computed(() => accounts.value.find((a) => a.id === form.fromAccountId))
const headers = [
  { title: 'Data', key: 'date' },
  { title: 'Din contul', key: 'fromAccountName' },
  { title: 'In contul', key: 'toAccountName' },
  { title: 'Descriere', key: 'description' },
  { title: 'Suma', key: 'amount', align: 'end' },
  { title: '', key: 'actions', sortable: false, align: 'end' },
]

async function load() {
  try {
    ;[transfers.value, accounts.value] = await Promise.all([
      transfersApi.list({ userId: session.userId }),
      accountsApi.list({ userId: session.userId }),
    ])
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!(await formRef.value.validate()).valid) return
  saving.value = true
  try {
    await transfersApi.create({ ...form, amount: Number(form.amount) })
    toast('Transfer efectuat')
    Object.assign(form, { amount: null, description: '' })
    formRef.value.resetValidation()
    load()
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}

async function remove(t) {
  if (!(await confirm('Anulezi transferul?', `${money(t.amount, currency.value)} se intorc din ${t.toAccountName} in ${t.fromAccountName}.`))) return
  try {
    await transfersApi.remove(t.id)
    toast('Transferul a fost anulat')
    load()
  } catch (e) {
    toastError(e)
  }
}

useLiveRefresh(load)
onMounted(load)
</script>

<template>
  <h2 class="page-title mb-4">Transferuri intre conturi</h2>
  <v-row>
    <v-col cols="12" md="4">
      <v-card title="Transfer nou" prepend-icon="mdi-bank-transfer">
        <v-card-text>
          <v-form ref="formRef" @submit.prevent="save">
            <v-select v-model="form.fromAccountId" :items="accounts" item-value="id" label="Din contul" :rules="[required]"
                      :item-title="(a) => `${a.name} (${money(a.balance, a.currency)})`" />
            <v-select v-model="form.toAccountId" :items="accounts" item-value="id" label="In contul"
                      :rules="[required, different]" :item-title="(a) => `${a.name} (${money(a.balance, a.currency)})`" />
            <v-text-field v-model="form.amount" label="Suma" type="number" step="0.01" :rules="[required, positive]"
                          :hint="fromAccount ? `Disponibil: ${money(fromAccount.balance, fromAccount.currency)}` : ''" persistent-hint />
            <v-text-field v-model="form.date" type="date" label="Data" class="mt-2" />
            <v-text-field v-model="form.description" label="Descriere (optional)" />
            <v-btn block color="primary" :loading="saving" type="submit">Transfera</v-btn>
          </v-form>
        </v-card-text>
      </v-card>
    </v-col>
    <v-col cols="12" md="8">
      <v-card title="Istoric transferuri" prepend-icon="mdi-history">
        <v-data-table :headers="headers" :items="transfers" :loading="loading" density="comfortable"
                      :sort-by="[{ key: 'date', order: 'desc' }]" no-data-text="Nu exista transferuri">
          <template #item.date="{ item }">{{ date(item.date) }}</template>
          <template #item.description="{ item }">{{ item.description || '—' }}</template>
          <template #item.amount="{ item }"><b>{{ money(item.amount, currency) }}</b></template>
          <template #item.actions="{ item }">
            <v-btn icon="mdi-undo" size="small" variant="text" color="error" title="Anuleaza" @click="remove(item)" />
          </template>
        </v-data-table>
      </v-card>
    </v-col>
  </v-row>
</template>
