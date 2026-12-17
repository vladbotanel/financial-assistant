<script setup>
import { ref, reactive, computed, watch } from 'vue'
import { accountsApi, categoriesApi, transactionsApi, aiApi } from '../api'
import { useSession } from '../composables/session'
import { toast, toastError } from '../composables/ui'
import { today, TX_TYPES } from '../utils'

/** Dialog pentru adaugarea / editarea unei tranzactii, cu sugestie de categorie de la AI. */
const open = defineModel({ type: Boolean, default: false })
const props = defineProps({ transaction: { type: Object, default: null } })
const emit = defineEmits(['saved'])

const { session } = useSession()
const accounts = ref([])
const categories = ref([])
const saving = ref(false)
const suggesting = ref(false)
const suggestion = ref(null)
const form = reactive({})
const formRef = ref(null)

const isEdit = computed(() => !!props.transaction?.id)
const categoryOptions = computed(() => categories.value.filter((c) => c.type === form.type))
const required = (v) => (v !== null && v !== undefined && v !== '') || 'Camp obligatoriu'
const positive = (v) => Number(v) > 0 || 'Suma trebuie sa fie pozitiva'

watch(open, async (isOpen) => {
  if (!isOpen) return
  const t = props.transaction
  Object.assign(form, {
    type: t?.type ?? 'EXPENSE',
    amount: t?.amount ?? null,
    accountId: t?.accountId ?? null,
    categoryId: t?.categoryId ?? null,
    description: t?.description ?? '',
    date: t?.date ?? today(),
    autoCategorize: !t,
  })
  suggestion.value = null
  try {
    ;[accounts.value, categories.value] = await Promise.all([
      accountsApi.list({ userId: session.userId }),
      categoriesApi.list({ userId: session.userId }),
    ])
    if (!form.accountId) form.accountId = (accounts.value.find((a) => a.type === 'CHECKING') ?? accounts.value[0])?.id ?? null
  } catch (e) {
    toastError(e)
  }
})

watch(() => form.type, () => {
  if (form.categoryId && !categoryOptions.value.some((c) => c.id === form.categoryId)) form.categoryId = null
})

async function suggest() {
  if (!form.description?.trim()) {
    toast('Scrie intai o descriere (ex: "Kaufland cumparaturi")', 'warning')
    return
  }
  suggesting.value = true
  try {
    suggestion.value = await aiApi.categorize({
      userId: session.userId, description: form.description, amount: form.amount, type: form.type,
    })
    if (suggestion.value.categoryId) form.categoryId = suggestion.value.categoryId
  } catch (e) {
    toastError(e)
  } finally {
    suggesting.value = false
  }
}

async function save() {
  const { valid } = await formRef.value.validate()
  if (!valid) return
  saving.value = true
  try {
    const body = { ...form, amount: Number(form.amount), autoCategorize: !form.categoryId && form.autoCategorize }
    const saved = isEdit.value
      ? await transactionsApi.update(props.transaction.id, body)
      : await transactionsApi.create(body)
    toast(isEdit.value ? 'Tranzactia a fost actualizata' : `Tranzactie adaugata${saved.aiCategorized ? ` (categorie aleasa de AI: ${saved.categoryName})` : ''}`)
    open.value = false
    emit('saved', saved)
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <v-dialog v-model="open" max-width="560">
    <v-card :title="isEdit ? 'Editeaza tranzactia' : 'Tranzactie noua'">
      <v-card-text>
        <v-form ref="formRef" @submit.prevent="save">
          <v-btn-toggle v-model="form.type" mandatory color="primary" variant="outlined" divided class="mb-4">
            <v-btn v-for="t in TX_TYPES" :key="t.value" :value="t.value"
                   :prepend-icon="t.value === 'EXPENSE' ? 'mdi-arrow-up' : 'mdi-arrow-down'">{{ t.title }}</v-btn>
          </v-btn-toggle>
          <v-row dense>
            <v-col cols="6">
              <v-text-field v-model="form.amount" label="Suma" type="number" step="0.01" :rules="[required, positive]" />
            </v-col>
            <v-col cols="6">
              <v-text-field v-model="form.date" label="Data" type="date" :rules="[required]" />
            </v-col>
          </v-row>
          <v-select v-model="form.accountId" :items="accounts" item-title="name" item-value="id" label="Cont"
                    :rules="[required]" />
          <v-text-field v-model="form.description" label="Descriere" placeholder="ex: Kaufland cumparaturi saptamana" />
          <div class="d-flex align-start ga-2">
            <v-select v-model="form.categoryId" :items="categoryOptions" item-title="name" item-value="id"
                      label="Categorie" clearable class="flex-grow-1">
              <template #item="{ props: p, item }">
                <v-list-item v-bind="p">
                  <template #prepend><span class="color-dot" :style="{ background: item.raw.color }" /></template>
                </v-list-item>
              </template>
            </v-select>
            <v-btn color="secondary" variant="tonal" height="48" prepend-icon="mdi-robot" :loading="suggesting"
                   @click="suggest">Sugereaza</v-btn>
          </div>
          <v-alert v-if="suggestion" density="compact" variant="tonal" class="mb-3"
                   :type="suggestion.categoryId ? 'success' : 'warning'">
            <template v-if="suggestion.categoryId">
              Categorie sugerata: <b>{{ suggestion.categoryName }}</b>
              ({{ { AI: 'decisa de modelul AI', HISTORY: 'invatata din tranzactiile tale', RULES: 'recunoscuta dupa cuvinte cheie' }[suggestion.source] }})
            </template>
            <template v-else>Nu am gasit o categorie potrivita. Alege-o manual.</template>
          </v-alert>
          <v-checkbox v-if="!form.categoryId && !isEdit" v-model="form.autoCategorize" hide-details density="compact"
                      label="Lasa AI-ul sa aleaga categoria la salvare" />
        </v-form>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn @click="open = false">Anuleaza</v-btn>
        <v-btn color="primary" variant="flat" :loading="saving" @click="save">Salveaza</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>
