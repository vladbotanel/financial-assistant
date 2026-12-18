<script setup>
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { NAV_ITEMS } from './router'
import { useSession } from './composables/session'
import { live, connectLive, disconnectLive, onLiveNotification } from './composables/live'
import ProfileDialog from './components/ProfileDialog.vue'
import { toastState, confirmState, answerConfirm, toast, toastError } from './composables/ui'
import { notificationsApi } from './api'
import { NOTIFICATION_META, dateTime } from './utils'

const route = useRoute()
const router = useRouter()
const { session, currentUser, isAdmin, restore, logout, clear } = useSession()
const drawer = ref(true)
const profileOpen = ref(false)
const navItems = computed(() => NAV_ITEMS.filter((item) => !item.admin || isAdmin.value))
const unread = ref(0)
const latest = ref([])
const loadError = ref(null)

async function refreshNotifications() {
  if (!session.userId) return
  try {
    const [count, list] = await Promise.all([
      notificationsApi.unreadCount(session.userId),
      notificationsApi.list(session.userId, true),
    ])
    unread.value = count.unread ?? count.count ?? Object.values(count)[0] ?? 0
    latest.value = list.slice(0, 6)
  } catch (e) {
    /* bara de sus nu trebuie sa blocheze pagina */
  }
}

async function openNotification(n) {
  try {
    await notificationsApi.markRead(n.id)
    await refreshNotifications()
  } catch (e) {
    toastError(e)
  }
  router.push('/notificari')
}

async function init() {
  loadError.value = null
  try {
    await restore()
    if (!session.user && !route.meta.public) router.replace('/login')
  } catch (e) {
    loadError.value = e
  }
}

async function signOut() {
  await logout()
  router.replace('/login')
}

// tokenul a expirat sau a fost sters pe server -> inapoi la login
window.addEventListener('auth-expired', () => {
  if (!session.user) return
  clear()
  router.replace({ path: '/login', query: { next: route.fullPath } })
})

watch(() => session.userId, (id) => {
  if (id) {
    connectLive(id, session.token)
    refreshNotifications()
  } else {
    disconnectLive()
    unread.value = 0
    latest.value = []
  }
}, { immediate: true })

onLiveNotification((n) => {
  const meta = NOTIFICATION_META[n.type] || NOTIFICATION_META.INFO
  toast(`${n.title}${n.message ? ' — ' + n.message : ''}`, meta.color, meta.icon)
  refreshNotifications()
})

window.addEventListener('notifications-changed', refreshNotifications)
init()
</script>

<template>
  <v-app>
    <!-- paginile de login / inregistrare: fara meniu -->
    <v-main v-if="route.meta.public">
      <v-alert v-if="loadError" type="error" variant="tonal" class="ma-4" title="Nu ma pot conecta la server">
        Porneste backend-ul (FinancialAssistantApplication, portul 8083) si apasa Reincearca.
        <template #append><v-btn @click="init">Reincearca</v-btn></template>
      </v-alert>
      <router-view />
    </v-main>

    <template v-else>
    <v-navigation-drawer v-model="drawer" color="primary" width="250">
      <div class="pa-4 d-flex align-center">
        <v-icon size="32" class="mr-2">mdi-finance</v-icon>
        <div>
          <div class="text-subtitle-1 font-weight-bold">Asistent financiar</div>
          <!-- <div class="text-caption" style="opacity: .8">Proiect SCD</div> -->
        </div>
      </div>
      <v-divider />
      <v-list nav density="compact">
        <v-list-item v-for="item in navItems" :key="item.path" :to="item.path" :prepend-icon="item.icon"
                     :title="item.title" exact>
          <template v-if="item.name === 'notifications' && unread" #append>
            <v-badge :content="unread" color="error" inline />
          </template>
        </v-list-item>
      </v-list>
    </v-navigation-drawer>

    <v-app-bar flat border>
      <v-app-bar-nav-icon @click="drawer = !drawer" />
      <v-app-bar-title>{{ $route.meta.title }}</v-app-bar-title>

      <v-chip :color="live.connected ? 'success' : 'grey'" size="small" variant="tonal" class="mr-3"
              :prepend-icon="live.connected ? 'mdi-access-point' : 'mdi-access-point-off'">
        {{ live.connected ? 'Live' : 'Offline' }}
      </v-chip>

      <v-menu location="bottom end" :close-on-content-click="false">
        <template #activator="{ props }">
          <v-btn icon v-bind="props" class="mr-2">
            <v-badge :content="unread" :model-value="unread > 0" color="error">
              <v-icon>mdi-bell-outline</v-icon>
            </v-badge>
          </v-btn>
        </template>
        <v-card width="380">
          <v-card-title class="text-subtitle-1">Notificari necitite</v-card-title>
          <v-list v-if="latest.length" density="compact" lines="two">
            <v-list-item v-for="n in latest" :key="n.id" @click="openNotification(n)"
                         :prepend-icon="(NOTIFICATION_META[n.type] || NOTIFICATION_META.INFO).icon"
                         :base-color="(NOTIFICATION_META[n.type] || NOTIFICATION_META.INFO).color"
                         :title="n.title" :subtitle="`${dateTime(n.createdAt)} · ${n.message || ''}`" />
          </v-list>
          <v-card-text v-else class="text-medium-emphasis">Nu ai notificari necitite.</v-card-text>
          <v-card-actions>
            <v-spacer />
            <v-btn to="/notificari" color="primary">Vezi toate</v-btn>
          </v-card-actions>
        </v-card>
      </v-menu>

      <v-menu v-if="currentUser" location="bottom end">
        <template #activator="{ props }">
          <v-btn v-bind="props" variant="tonal" prepend-icon="mdi-account-circle" append-icon="mdi-menu-down"
                 class="mr-4 text-none">
            {{ currentUser.fullName }}
            <v-chip v-if="isAdmin" size="x-small" color="primary" class="ml-2">admin</v-chip>
          </v-btn>
        </template>
        <v-list density="compact" min-width="240">
          <v-list-item :title="currentUser.fullName" :subtitle="currentUser.email" />
          <v-divider />
          <v-list-item prepend-icon="mdi-account-edit" title="Profilul meu" @click="profileOpen = true" />
          <v-list-item prepend-icon="mdi-logout" title="Deconectare" base-color="error" @click="signOut" />
        </v-list>
      </v-menu>
    </v-app-bar>

    <v-main>
      <v-container fluid class="pa-6">
        <v-alert v-if="loadError" type="error" variant="tonal" class="mb-4" title="Nu ma pot conecta la server">
          Porneste backend-ul (FinancialAssistantApplication, portul 8083) si apasa Reincearca.
          <template #append><v-btn @click="init">Reincearca</v-btn></template>
        </v-alert>
        <router-view v-if="session.userId" v-slot="{ Component }">
          <component :is="Component" :key="session.userId" />
        </router-view>
      </v-container>
    </v-main>
    <ProfileDialog v-model="profileOpen" />
    </template>

    <v-snackbar v-model="toastState.show" :color="toastState.color" location="top right" timeout="5000" multi-line>
      <v-icon v-if="toastState.icon" class="mr-2">{{ toastState.icon }}</v-icon>{{ toastState.text }}
      <template #actions><v-btn icon="mdi-close" variant="text" @click="toastState.show = false" /></template>
    </v-snackbar>

    <v-dialog v-model="confirmState.show" max-width="440" persistent>
      <v-card>
        <v-card-title>{{ confirmState.title }}</v-card-title>
        <v-card-text>{{ confirmState.text }}</v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn @click="answerConfirm(false)">Anuleaza</v-btn>
          <v-btn color="error" variant="flat" @click="answerConfirm(true)">Confirma</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>
  </v-app>
</template>
