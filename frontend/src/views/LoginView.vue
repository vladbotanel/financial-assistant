<script setup>
import { ref, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AuthCard from '../components/AuthCard.vue'
import { useSession } from '../composables/session'
import { errorMessage } from '../api/http'

const route = useRoute()
const router = useRouter()
const { login } = useSession()
const form = reactive({ email: '', password: '' })
const formRef = ref(null)
const loading = ref(false)
const error = ref('')
const showPassword = ref(false)
const required = (v) => !!v || 'Camp obligatoriu'

async function submit() {
  if (!(await formRef.value.validate()).valid) return
  loading.value = true
  error.value = ''
  try {
    await login(form.email.trim(), form.password)
    const next = typeof route.query.next === 'string' && route.query.next.startsWith('/') ? route.query.next : '/'
    router.replace(next)
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthCard title="Asistent financiar" subtitle="Intra in contul tau">
    <v-form ref="formRef" @submit.prevent="submit">
      <v-alert v-if="error" type="error" variant="tonal" density="compact" class="mb-4">{{ error }}</v-alert>
      <v-text-field v-model="form.email" label="Email" type="email" autocomplete="username"
                    prepend-inner-icon="mdi-email-outline" :rules="[required]" autofocus />
      <v-text-field v-model="form.password" label="Parola" :type="showPassword ? 'text' : 'password'"
                    autocomplete="current-password" prepend-inner-icon="mdi-lock-outline" :rules="[required]"
                    :append-inner-icon="showPassword ? 'mdi-eye-off' : 'mdi-eye'"
                    @click:append-inner="showPassword = !showPassword" />
      <v-btn type="submit" color="primary" size="large" block :loading="loading" class="mt-2">Intra in cont</v-btn>
    </v-form>
    <div class="text-center mt-6 text-body-2">
      Nu ai cont?
      <router-link to="/inregistrare">Creeaza unul nou</router-link>
    </div>
  </AuthCard>
</template>
