<script setup>
import { ref, reactive, watch } from 'vue'
import { usersApi } from '../api'
import { useSession } from '../composables/session'
import { toast, toastError } from '../composables/ui'

const model = defineModel({ type: Boolean })
const { currentUser, setUser } = useSession()
const formRef = ref(null)
const saving = ref(false)
const form = reactive({ fullName: '', email: '', currency: 'RON', password: '' })

const required = (v) => !!v || 'Camp obligatoriu'
const emailRule = (v) => /.+@.+\..+/.test(v || '') || 'Email invalid'
const passwordRule = (v) => !v || v.length >= 6 || 'Minim 6 caractere'

watch(model, (open) => {
  if (open && currentUser.value) {
    Object.assign(form, { fullName: currentUser.value.fullName, email: currentUser.value.email,
      currency: currentUser.value.currency, password: '' })
  }
})

async function save() {
  if (!(await formRef.value.validate()).valid) return
  saving.value = true
  try {
    const body = { fullName: form.fullName, email: form.email, currency: form.currency }
    if (form.password) body.password = form.password
    setUser(await usersApi.update(currentUser.value.id, body))
    toast(form.password ? 'Profil si parola actualizate' : 'Profil actualizat')
    model.value = false
  } catch (e) {
    toastError(e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <v-dialog v-model="model" max-width="440">
    <v-card title="Profilul meu">
      <v-card-text>
        <v-form ref="formRef" @submit.prevent="save">
          <v-text-field v-model="form.fullName" label="Nume complet" :rules="[required]" />
          <v-text-field v-model="form.email" label="Email" :rules="[required, emailRule]" />
          <v-select v-model="form.currency" label="Moneda" :items="['RON', 'EUR', 'USD', 'GBP']" />
          <v-text-field v-model="form.password" label="Parola noua (optional)" type="password"
                        autocomplete="new-password" hint="Lasa gol ca sa pastrezi parola actuala" persistent-hint
                        :rules="[passwordRule]" />
        </v-form>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn @click="model = false">Anuleaza</v-btn>
        <v-btn color="primary" variant="flat" :loading="saving" @click="save">Salveaza</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>
