import { reactive, computed } from 'vue'
import { usersApi } from '../api'

/** Utilizatorul curent (nu avem autentificare; il alegem din lista si il tinem in localStorage). */
const state = reactive({
  userId: Number(localStorage.getItem('userId')) || null,
  users: [],
  loaded: false,
})

async function loadUsers() {
  state.users = await usersApi.list()
  if (!state.users.some((u) => u.id === state.userId)) {
    selectUser(state.users[0]?.id ?? null)
  }
  state.loaded = true
}

function selectUser(id) {
  state.userId = id
  if (id) localStorage.setItem('userId', String(id))
  else localStorage.removeItem('userId')
}

const currentUser = computed(() => state.users.find((u) => u.id === state.userId) || null)
const currency = computed(() => currentUser.value?.currency || 'RON')

export function useSession() {
  return { session: state, currentUser, currency, loadUsers, selectUser }
}
