<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { notificationsApi } from '../api'
import { useSession } from '../composables/session'
import { onLiveNotification } from '../composables/live'
import { toast, toastError, confirm } from '../composables/ui'
import { NOTIFICATION_META, dateTime } from '../utils'

const { session } = useSession()
const items = ref([])
const unreadOnly = ref(false)
const loading = ref(true)
const dialog = ref(false)
const formRef = ref(null)
const form = reactive({ title: '', message: '' })
const meta = (type) => NOTIFICATION_META[type] || NOTIFICATION_META.INFO

const changed = () => window.dispatchEvent(new Event('notifications-changed'))

async function load() {
  try {
    items.value = await notificationsApi.list(session.userId, unreadOnly.value)
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

async function markRead(n) {
  try {
    await notificationsApi.markRead(n.id)
    changed()
    load()
  } catch (e) {
    toastError(e)
  }
}

async function markAll() {
  try {
    const res = await notificationsApi.markAllRead(session.userId)
    toast(`Am marcat ${Object.values(res)[0] ?? ''} notificari ca citite`)
    changed()
    load()
  } catch (e) {
    toastError(e)
  }
}

async function remove(n) {
  if (!(await confirm('Stergi notificarea?', n.title))) return
  try {
    await notificationsApi.remove(n.id)
    changed()
    load()
  } catch (e) {
    toastError(e)
  }
}

async function create() {
  if (!(await formRef.value.validate()).valid) return
  try {
    await notificationsApi.create({ userId: session.userId, ...form })
    dialog.value = false
    Object.assign(form, { title: '', message: '' })
    load()
  } catch (e) {
    toastError(e)
  }
}

const off = onLiveNotification(() => load())
onBeforeUnmount(off)
onMounted(load)
</script>

<template>
  <div class="d-flex align-center mb-4">
    <h2 class="page-title">Notificari</h2>
    <v-switch v-model="unreadOnly" label="Doar necitite" color="primary" hide-details density="compact" class="ml-6" @update:model-value="load" />
    <v-spacer />
    <v-btn variant="tonal" prepend-icon="mdi-check-all" class="mr-2" @click="markAll">Marcheaza toate ca citite</v-btn>
    <v-btn color="primary" prepend-icon="mdi-bell-plus" @click="dialog = true">Memento nou</v-btn>
  </div>

  <v-alert type="info" variant="tonal" density="compact" class="mb-4">
    Notificarile apar instant prin WebSocket: alerte de buget (80% si 100%), plati scadente, plati procesate sau esuate,
    obiective atinse. Incearca sa adaugi o cheltuiala mare din alt tab.
  </v-alert>

  <v-progress-linear v-if="loading" indeterminate color="primary" />
  <v-card>
    <v-list lines="two">
      <v-list-item v-for="n in items" :key="n.id" :class="n.read ? '' : 'bg-blue-grey-lighten-5'">
        <template #prepend>
          <v-avatar :color="meta(n.type).color" variant="tonal"><v-icon>{{ meta(n.type).icon }}</v-icon></v-avatar>
        </template>
        <v-list-item-title :class="n.read ? '' : 'font-weight-bold'">{{ n.title }}</v-list-item-title>
        <v-list-item-subtitle>{{ n.message }}</v-list-item-subtitle>
        <div class="text-caption text-medium-emphasis">{{ dateTime(n.createdAt) }}</div>
        <template #append>
          <v-btn v-if="!n.read" icon="mdi-check" size="small" variant="text" title="Marcheaza ca citita" @click="markRead(n)" />
          <v-btn icon="mdi-delete" size="small" variant="text" color="error" @click="remove(n)" />
        </template>
      </v-list-item>
      <v-list-item v-if="!items.length && !loading" subtitle="Nicio notificare." />
    </v-list>
  </v-card>

  <v-dialog v-model="dialog" max-width="440">
    <v-card title="Memento nou">
      <v-card-text>
        <v-form ref="formRef" @submit.prevent="create">
          <v-text-field v-model="form.title" label="Titlu" :rules="[(v) => !!v || 'Camp obligatoriu']" />
          <v-textarea v-model="form.message" label="Mesaj" rows="3" />
        </v-form>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn @click="dialog = false">Anuleaza</v-btn>
        <v-btn color="primary" variant="flat" @click="create">Salveaza</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>
