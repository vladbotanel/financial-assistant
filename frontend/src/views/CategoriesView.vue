<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { categoriesApi } from '../api'
import { useSession } from '../composables/session'
import { toast, toastError, confirm } from '../composables/ui'
import { TX_TYPES } from '../utils'

const { session } = useSession()
const categories = ref([])
const dialog = ref(false)
const saving = ref(false)
const editId = ref(null)
const formRef = ref(null)
const form = reactive({ name: '', type: 'EXPENSE', color: '#1E6F5C' })
const required = (v) => !!v || 'Camp obligatoriu'

const expense = computed(() => categories.value.filter((c) => c.type === 'EXPENSE'))
const income = computed(() => categories.value.filter((c) => c.type === 'INCOME'))

async function load() {
  try {
    categories.value = await categoriesApi.list({ userId: session.userId })
  } catch (e) {
    toastError(e)
  }
}

function openDialog(c = null, type = 'EXPENSE') {
  editId.value = c?.id ?? null
  Object.assign(form, { name: c?.name ?? '', type: c?.type ?? type, color: c?.color ?? '#1E6F5C' })
  dialog.value = true
}

async function save() {
  if (!(await formRef.value.validate()).valid) return
  saving.value = true
  try {
    const body = { ...form, userId: session.userId, color: form.color.slice(0, 7).toUpperCase() }
    if (editId.value) await categoriesApi.update(editId.value, body)
    else await categoriesApi.create(body)
    toast('Categoria a fost salvata')
    dialog.value = false
    load()
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}

async function remove(c) {
  if (!(await confirm(`Stergi categoria "${c.name}"?`, 'Nu se poate sterge daca are tranzactii sau plati recurente. Bugetele ei se sterg odata cu ea.'))) return
  try {
    await categoriesApi.remove(c.id)
    toast('Categoria a fost stearsa')
    load()
  } catch (e) {
    toastError(e)
  }
}

onMounted(load)
</script>

<template>
  <div class="d-flex align-center mb-4">
    <h2 class="page-title">Categorii</h2>
    <v-spacer />
    <v-btn color="primary" prepend-icon="mdi-plus" @click="openDialog()">Categorie noua</v-btn>
  </div>
  <v-row>
    <v-col v-for="group in [{ title: 'Cheltuieli', list: expense, type: 'EXPENSE' }, { title: 'Venituri', list: income, type: 'INCOME' }]"
           :key="group.type" cols="12" md="6">
      <v-card :title="group.title">
        <template #append>
          <v-btn icon="mdi-plus" size="small" variant="text" @click="openDialog(null, group.type)" />
        </template>
        <v-list density="compact">
          <v-list-item v-for="c in group.list" :key="c.id" :title="c.name">
            <template #prepend><span class="color-dot" :style="{ background: c.color }" /></template>
            <template #append>
              <v-btn icon="mdi-pencil" size="small" variant="text" @click="openDialog(c)" />
              <v-btn icon="mdi-delete" size="small" variant="text" color="error" @click="remove(c)" />
            </template>
          </v-list-item>
        </v-list>
      </v-card>
    </v-col>
  </v-row>

  <v-dialog v-model="dialog" max-width="420">
    <v-card :title="editId ? 'Editeaza categoria' : 'Categorie noua'">
      <v-card-text>
        <v-form ref="formRef" @submit.prevent="save">
          <v-text-field v-model="form.name" label="Nume" :rules="[required]" />
          <v-select v-model="form.type" :items="TX_TYPES" label="Tip" />
          <div class="text-caption mb-1">Culoare</div>
          <v-color-picker v-model="form.color" mode="hex" :modes="['hex']" hide-inputs show-swatches elevation="0" width="100%" />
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
