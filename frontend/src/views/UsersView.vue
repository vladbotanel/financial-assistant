<script setup>
import { ref, reactive } from 'vue'
import { usersApi } from '../api'
import { useSession } from '../composables/session'
import { toast, toastError, confirm } from '../composables/ui'
import { dateTime } from '../utils'

const { session, loadUsers, selectUser } = useSession()
const dialog = ref(false)
const saving = ref(false)
const formRef = ref(null)
const form = reactive({ id: null, fullName: '', email: '', currency: 'RON' })
const required = (v) => !!v || 'Camp obligatoriu'
const emailRule = (v) => /.+@.+\..+/.test(v || '') || 'Email invalid'
const currencyRule = (v) => /^[A-Z]{3}$/.test(v || '') || 'Cod de 3 litere mari, ex: RON'

function openDialog(u = null) {
  Object.assign(form, { id: u?.id ?? null, fullName: u?.fullName ?? '', email: u?.email ?? '', currency: u?.currency ?? 'RON' })
  dialog.value = true
}

async function save() {
  if (!(await formRef.value.validate()).valid) return
  saving.value = true
  try {
    const { id, ...body } = form
    const saved = id ? await usersApi.update(id, body) : await usersApi.create(body)
    toast(id ? 'Utilizator actualizat' : 'Utilizator creat, cu categoriile implicite')
    dialog.value = false
    await loadUsers()
    if (!id) selectUser(saved.id)
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}

async function remove(u) {
  if (!(await confirm(`Stergi utilizatorul ${u.fullName}?`, 'Se sterg si toate datele lui: conturi, tranzactii, bugete, obiective, plati recurente si notificari.'))) return
  try {
    await usersApi.remove(u.id)
    toast('Utilizatorul a fost sters')
    await loadUsers()
  } catch (e) {
    toastError(e)
  }
}
</script>

<template>
  <div class="d-flex align-center mb-4">
    <h2 class="page-title">Utilizatori</h2>
    <v-spacer />
    <v-btn color="primary" prepend-icon="mdi-account-plus" @click="openDialog()">Utilizator nou</v-btn>
  </div>
  <v-card>
    <v-table>
      <thead><tr><th>Nume</th><th>Email</th><th>Moneda</th><th>Creat la</th><th></th></tr></thead>
      <tbody>
        <tr v-for="u in session.users" :key="u.id">
          <td>
            {{ u.fullName }}
            <v-chip v-if="u.id === session.userId" size="x-small" color="primary" class="ml-2">curent</v-chip>
          </td>
          <td>{{ u.email }}</td>
          <td>{{ u.currency }}</td>
          <td>{{ dateTime(u.createdAt) }}</td>
          <td class="text-right">
            <v-btn v-if="u.id !== session.userId" size="small" variant="tonal" @click="selectUser(u.id)">Foloseste</v-btn>
            <v-btn icon="mdi-pencil" size="small" variant="text" @click="openDialog(u)" />
            <v-btn icon="mdi-delete" size="small" variant="text" color="error" @click="remove(u)" />
          </td>
        </tr>
      </tbody>
    </v-table>
  </v-card>

  <v-dialog v-model="dialog" max-width="440">
    <v-card :title="form.id ? 'Editeaza utilizatorul' : 'Utilizator nou'">
      <v-card-text>
        <v-form ref="formRef" @submit.prevent="save">
          <v-text-field v-model="form.fullName" label="Nume complet" :rules="[required]" />
          <v-text-field v-model="form.email" label="Email" :rules="[required, emailRule]" />
          <v-text-field v-model="form.currency" label="Moneda" :rules="[currencyRule]" />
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
