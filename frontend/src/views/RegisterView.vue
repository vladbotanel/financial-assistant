<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import AuthCard from '../components/AuthCard.vue'
import { useSession } from '../composables/session'
import { errorMessage } from '../api/http'

const router = useRouter()
const { register } = useSession()
const form = reactive({ fullName: '', email: '', password: '', password2: '', currency: 'RON' })
const formRef = ref(null)
const loading = ref(false)
const error = ref('')
const showPassword = ref(false)

const required = (v) => !!v || 'Camp obligatoriu'
const emailRule = (v) => /.+@.+\..+/.test(v || '') || 'Email invalid'
const passwordRule = (v) => (v || '').length >= 6 || 'Minim 6 caractere'
const sameRule = (v) => v === form.password || 'Parolele nu coincid'

async function submit() {
  if (!(await formRef.value.validate()).valid) return
  loading.value = true
  error.value = ''
  try {
    await register({
      fullName: form.fullName.trim(),
      email: form.email.trim(),
      password: form.password,
      currency: form.currency,
    })
    router.replace('/')
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthCard title="Cont nou" subtitle="Iti faci cont in cateva secunde">
    <v-form ref="formRef" @submit.prevent="submit">
      <v-alert v-if="error" type="error" variant="tonal" density="compact" class="mb-4">{{ error }}</v-alert>
      <v-text-field v-model="form.fullName" label="Nume complet" prepend-inner-icon="mdi-account-outline"
                    autocomplete="name" :rules="[required]" autofocus />
      <v-text-field v-model="form.email" label="Email" type="email" prepend-inner-icon="mdi-email-outline"
                    autocomplete="username" :rules="[required, emailRule]" />
      <v-text-field v-model="form.password" label="Parola" :type="showPassword ? 'text' : 'password'"
                    prepend-inner-icon="mdi-lock-outline" autocomplete="new-password" :rules="[required, passwordRule]"
                    :append-inner-icon="showPassword ? 'mdi-eye-off' : 'mdi-eye'"
                    @click:append-inner="showPassword = !showPassword" />
      <v-text-field v-model="form.password2" label="Repeta parola" :type="showPassword ? 'text' : 'password'"
                    prepend-inner-icon="mdi-lock-check-outline" autocomplete="new-password" :rules="[required, sameRule]" />
      <v-select v-model="form.currency" label="Moneda" :items="['RON', 'EUR', 'USD', 'GBP']"
                prepend-inner-icon="mdi-cash" />
      <v-btn type="submit" color="primary" size="large" block :loading="loading" class="mt-2">Creeaza contul</v-btn>
    </v-form>
    <div class="text-center mt-6 text-body-2">
      Ai deja cont?
      <router-link to="/login">Intra in cont</router-link>
    </div>
  </AuthCard>
</template>
