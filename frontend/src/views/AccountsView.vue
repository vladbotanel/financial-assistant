<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { accountsApi } from '../api'
import { useSession } from '../composables/session'
import { useLiveRefresh } from '../composables/live'
import { toast, toastError, confirm } from '../composables/ui'
import { money, dateTime, ACCOUNT_TYPES, label } from '../utils'

const { session, currency } = useSession()
const accounts = ref([])
const loading = ref(true)
const dialog = ref(false)
const saving = ref(false)
const editId = ref(null)
const formRef = ref(null)
const form = reactive({ name: '', type: 'CHECKING', currency: 'RON', initialBalance: 0 })
const required = (v) => !!v || 'Camp obligatoriu'
const currencyRule = (v) => /^[A-Z]{3}$/.test(v || '') || 'Cod de 3 litere mari, ex: RON'

const total = computed(() => accounts.value.reduce((s, a) => s + Number(a.balance), 0))
const meta = (type) => ACCOUNT_TYPES.find((t) => t.value === type) || {}

async function load() {
  try {
    accounts.value = await accountsApi.list({ userId: session.userId })
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

function openDialog(account = null) {
  editId.value = account?.id ?? null
  Object.assign(form, {
    name: account?.name ?? '',
    type: account?.type ?? 'CHECKING',
    currency: account?.currency ?? currency.value,
    initialBalance: 0,
  })
  dialog.value = true
}

async function save() {
  if (!(await formRef.value.validate()).valid) return
  saving.value = true
  try {
    const body = { ...form, userId: session.userId, initialBalance: Number(form.initialBalance || 0) }
    if (editId.value) await accountsApi.update(editId.value, body)
    else await accountsApi.create(body)
    toast(editId.value ? 'Contul a fost actualizat' : 'Cont creat')
    dialog.value = false
    load()
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}

async function remove(a) {
  if (!(await confirm(`Stergi contul "${a.name}"?`, 'Se poate sterge doar un cont cu soldul 0. Tranzactiile lui raman in istoric, iar platile lui recurente se opresc.'))) return
  try {
    await accountsApi.remove(a.id)
    toast('Contul a fost sters')
    load()
  } catch (e) {
    toastError(e)
  }
}

useLiveRefresh(load)
onMounted(load)
</script>

<template>
  <div class="d-flex align-center mb-4">
    <h2 class="page-title">Conturi</h2>
    <v-chip class="ml-4" color="primary" variant="tonal">Total: {{ money(total, currency) }}</v-chip>
    <v-spacer />
    <v-btn variant="tonal" prepend-icon="mdi-bank-transfer" to="/transferuri" class="mr-2">Transfer</v-btn>
    <v-btn color="primary" prepend-icon="mdi-plus" @click="openDialog()">Cont nou</v-btn>
  </div>

  <v-progress-linear v-if="loading" indeterminate color="primary" />
  <v-row>
    <v-col v-for="a in accounts" :key="a.id" cols="12" sm="6" lg="4">
      <v-card>
        <v-card-item>
          <template #prepend>
            <v-avatar color="primary" variant="tonal"><v-icon>{{ meta(a.type).icon }}</v-icon></v-avatar>
          </template>
          <v-card-title>{{ a.name }}</v-card-title>
          <v-card-subtitle>{{ label(ACCOUNT_TYPES, a.type) }} · {{ a.currency }}</v-card-subtitle>
        </v-card-item>
        <v-card-text>
          <div class="text-h5 font-weight-bold" :class="a.balance < 0 ? 'money-neg' : ''">{{ money(a.balance, a.currency) }}</div>
          <div class="text-caption text-medium-emphasis">Creat la {{ dateTime(a.createdAt) }}</div>
        </v-card-text>
        <v-card-actions>
          <v-btn size="small" prepend-icon="mdi-format-list-bulleted" :to="{ path: '/tranzactii', query: { accountId: a.id } }">Tranzactii</v-btn>
          <v-spacer />
          <v-btn icon="mdi-pencil" size="small" variant="text" @click="openDialog(a)" />
          <v-btn icon="mdi-delete" size="small" variant="text" color="error" @click="remove(a)" />
        </v-card-actions>
      </v-card>
    </v-col>
  </v-row>

  <v-dialog v-model="dialog" max-width="480">
    <v-card :title="editId ? 'Editeaza contul' : 'Cont nou'">
      <v-card-text>
        <v-form ref="formRef" @submit.prevent="save">
          <v-text-field v-model="form.name" label="Nume" :rules="[required]" />
          <v-select v-model="form.type" :items="ACCOUNT_TYPES" label="Tip" />
          <v-text-field v-model="form.currency" label="Moneda" :rules="[currencyRule]" />
          <v-text-field v-if="!editId" v-model="form.initialBalance" label="Sold initial" type="number" step="0.01"
                        hint="Soldul se modifica apoi doar prin tranzactii si transferuri" persistent-hint />
          <v-alert v-else type="info" variant="tonal" density="compact">
            Soldul nu se editeaza manual: se schimba doar prin tranzactii, transferuri si contributii.
          </v-alert>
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
