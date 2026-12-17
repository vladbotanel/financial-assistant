<script setup>
import { ref, reactive, onMounted } from 'vue'
import { goalsApi, accountsApi } from '../api'
import { useSession } from '../composables/session'
import { useLiveRefresh } from '../composables/live'
import { toast, toastError, confirm } from '../composables/ui'
import { money, date, today } from '../utils'

const { session, currency } = useSession()
const goals = ref([])
const accounts = ref([])
const statusFilter = ref(null)
const loading = ref(true)
const required = (v) => (v !== null && v !== '' && v !== undefined) || 'Camp obligatoriu'
const positive = (v) => Number(v) > 0 || 'Valoarea trebuie sa fie pozitiva'

// dialog obiectiv
const goalDialog = ref(false)
const goalForm = reactive({ id: null, name: '', targetAmount: null, deadline: null })
const goalFormRef = ref(null)
// dialog contributie
const contribDialog = ref(false)
const contribGoal = ref(null)
const contribForm = reactive({ accountId: null, amount: null, date: today(), note: '' })
const contribFormRef = ref(null)
// istoric contributii
const historyDialog = ref(false)
const historyGoal = ref(null)
const history = ref([])
const saving = ref(false)

async function load() {
  try {
    ;[goals.value, accounts.value] = await Promise.all([
      goalsApi.list({ userId: session.userId, status: statusFilter.value }),
      accountsApi.list({ userId: session.userId }),
    ])
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

function openGoal(g = null) {
  Object.assign(goalForm, { id: g?.id ?? null, name: g?.name ?? '', targetAmount: g?.targetAmount ?? null, deadline: g?.deadline ?? null })
  goalDialog.value = true
}

async function saveGoal() {
  if (!(await goalFormRef.value.validate()).valid) return
  saving.value = true
  try {
    const body = { userId: session.userId, name: goalForm.name, targetAmount: Number(goalForm.targetAmount), deadline: goalForm.deadline || null }
    if (goalForm.id) await goalsApi.update(goalForm.id, body)
    else await goalsApi.create(body)
    toast('Obiectivul a fost salvat')
    goalDialog.value = false
    load()
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}

async function removeGoal(g) {
  if (!(await confirm(`Stergi obiectivul "${g.name}"?`, `Cei ${money(g.currentAmount, currency.value)} pusi deoparte se intorc in conturile din care au venit.`))) return
  try {
    await goalsApi.remove(g.id)
    toast('Obiectivul a fost sters, banii au fost returnati')
    load()
  } catch (e) {
    toastError(e)
  }
}

function openContribution(g) {
  contribGoal.value = g
  Object.assign(contribForm, { accountId: accounts.value[0]?.id ?? null, amount: g.monthlyNeeded ?? null, date: today(), note: '' })
  contribDialog.value = true
}

async function saveContribution() {
  if (!(await contribFormRef.value.validate()).valid) return
  saving.value = true
  try {
    const updated = await goalsApi.contribute(contribGoal.value.id, { ...contribForm, amount: Number(contribForm.amount) })
    toast(updated.status === 'COMPLETED' ? `Felicitari! Ai atins obiectivul "${updated.name}"` : 'Contributie adaugata')
    contribDialog.value = false
    load()
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}

async function openHistory(g) {
  historyGoal.value = g
  historyDialog.value = true
  try {
    history.value = await goalsApi.contributions(g.id)
  } catch (e) {
    toastError(e)
  }
}

async function removeContribution(c) {
  if (!(await confirm('Anulezi contributia?', `${money(c.amount, currency.value)} se intorc in ${c.accountName}.`))) return
  try {
    historyGoal.value = await goalsApi.removeContribution(historyGoal.value.id, c.id)
    history.value = await goalsApi.contributions(historyGoal.value.id)
    toast('Contributia a fost anulata')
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
    <h2 class="page-title">Obiective de economisire</h2>
    <v-btn-toggle v-model="statusFilter" class="ml-4" density="compact" variant="outlined" color="primary" @update:model-value="load">
      <v-btn :value="null">Toate</v-btn>
      <v-btn value="ACTIVE">Active</v-btn>
      <v-btn value="COMPLETED">Atinse</v-btn>
    </v-btn-toggle>
    <v-spacer />
    <v-btn color="primary" prepend-icon="mdi-plus" @click="openGoal()">Obiectiv nou</v-btn>
  </div>

  <v-progress-linear v-if="loading" indeterminate color="primary" />
  <v-row>
    <v-col v-for="g in goals" :key="g.id" cols="12" md="6" lg="4">
      <v-card class="h-100">
        <v-card-item>
          <template #prepend>
            <v-avatar :color="g.status === 'COMPLETED' ? 'success' : 'secondary'" variant="tonal">
              <v-icon>{{ g.status === 'COMPLETED' ? 'mdi-trophy' : 'mdi-flag-checkered' }}</v-icon>
            </v-avatar>
          </template>
          <v-card-title>{{ g.name }}</v-card-title>
          <v-card-subtitle>{{ g.deadline ? `Termen: ${date(g.deadline)}` : 'Fara termen limita' }}</v-card-subtitle>
        </v-card-item>
        <v-card-text>
          <div class="d-flex justify-space-between mb-1">
            <b>{{ money(g.currentAmount, currency) }}</b>
            <span class="text-medium-emphasis">din {{ money(g.targetAmount, currency) }}</span>
          </div>
          <v-progress-linear :model-value="g.percentComplete" :color="g.status === 'COMPLETED' ? 'success' : 'secondary'" height="14" rounded>
            <small class="font-weight-bold">{{ Math.round(g.percentComplete) }}%</small>
          </v-progress-linear>
          <div class="mt-3 text-body-2">
            <template v-if="g.status === 'COMPLETED'">Obiectiv atins!</template>
            <template v-else>
              Mai ai nevoie de <b>{{ money(g.remainingAmount, currency) }}</b>.
              <span v-if="g.monthlyNeeded">Adica ~<b>{{ money(g.monthlyNeeded, currency) }}</b> pe luna ({{ g.monthsLeft }} luni ramase).</span>
            </template>
          </div>
        </v-card-text>
        <v-card-actions>
          <v-btn v-if="g.status !== 'COMPLETED'" color="secondary" variant="tonal" prepend-icon="mdi-cash-plus" @click="openContribution(g)">Contribuie</v-btn>
          <v-btn prepend-icon="mdi-history" @click="openHistory(g)">Istoric</v-btn>
          <v-spacer />
          <v-btn icon="mdi-pencil" size="small" variant="text" @click="openGoal(g)" />
          <v-btn icon="mdi-delete" size="small" variant="text" color="error" @click="removeGoal(g)" />
        </v-card-actions>
      </v-card>
    </v-col>
    <v-col v-if="!goals.length && !loading" cols="12"><v-alert variant="tonal" type="info">Nu exista obiective.</v-alert></v-col>
  </v-row>

  <v-dialog v-model="goalDialog" max-width="440">
    <v-card :title="goalForm.id ? 'Editeaza obiectivul' : 'Obiectiv nou'">
      <v-card-text>
        <v-form ref="goalFormRef" @submit.prevent="saveGoal">
          <v-text-field v-model="goalForm.name" label="Nume (ex: Vacanta in Grecia)" :rules="[required]" />
          <v-text-field v-model="goalForm.targetAmount" label="Suma tinta" type="number" step="0.01" :rules="[required, positive]" />
          <v-text-field v-model="goalForm.deadline" label="Termen (optional)" type="date" clearable />
        </v-form>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn @click="goalDialog = false">Anuleaza</v-btn>
        <v-btn color="primary" variant="flat" :loading="saving" @click="saveGoal">Salveaza</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>

  <v-dialog v-model="contribDialog" max-width="440">
    <v-card :title="`Contributie la ${contribGoal?.name}`">
      <v-card-text>
        <v-form ref="contribFormRef" @submit.prevent="saveContribution">
          <v-select v-model="contribForm.accountId" :items="accounts" item-value="id" label="Din contul" :rules="[required]"
                    :item-title="(a) => `${a.name} (${money(a.balance, a.currency)})`" />
          <v-text-field v-model="contribForm.amount" label="Suma" type="number" step="0.01" :rules="[required, positive]"
                        :hint="contribGoal ? `Mai lipsesc ${money(contribGoal.remainingAmount, currency)}` : ''" persistent-hint />
          <v-text-field v-model="contribForm.date" label="Data" type="date" class="mt-2" />
          <v-text-field v-model="contribForm.note" label="Nota (optional)" />
        </v-form>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn @click="contribDialog = false">Anuleaza</v-btn>
        <v-btn color="primary" variant="flat" :loading="saving" @click="saveContribution">Contribuie</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>

  <v-dialog v-model="historyDialog" max-width="620">
    <v-card :title="`Contributii · ${historyGoal?.name}`">
      <v-table density="compact">
        <thead><tr><th>Data</th><th>Cont</th><th>Nota</th><th class="text-right">Suma</th><th></th></tr></thead>
        <tbody>
          <tr v-for="c in history" :key="c.id">
            <td>{{ date(c.date) }}</td>
            <td>{{ c.accountName }}</td>
            <td>{{ c.note || '—' }}</td>
            <td class="text-right">{{ money(c.amount, currency) }}</td>
            <td class="text-right"><v-btn icon="mdi-undo" size="small" variant="text" color="error" @click="removeContribution(c)" /></td>
          </tr>
          <tr v-if="!history.length"><td colspan="5" class="text-medium-emphasis">Nicio contributie inca.</td></tr>
        </tbody>
      </v-table>
      <v-card-actions><v-spacer /><v-btn @click="historyDialog = false">Inchide</v-btn></v-card-actions>
    </v-card>
  </v-dialog>
</template>
