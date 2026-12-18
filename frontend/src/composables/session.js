import { reactive, computed } from 'vue'
import { authApi } from '../api'
import { TOKEN_KEY } from '../api/http'

/**
 * Utilizatorul autentificat. Tokenul primit la login se tine in localStorage,
 * ca sa ramai logat si dupa ce reincarci pagina (sesiunea expira dupa 7 zile).
 */
const state = reactive({
  token: localStorage.getItem(TOKEN_KEY),
  user: null,
  loaded: false,
})

const currentUser = computed(() => state.user)
const currency = computed(() => state.user?.currency || 'RON')
const isAdmin = computed(() => state.user?.role === 'ADMIN')

// paginile existente folosesc session.userId
Object.defineProperty(state, 'userId', { get: () => state.user?.id ?? null, enumerable: true })

function saveLogin({ token, user }) {
  state.token = token
  state.user = user
  localStorage.setItem(TOKEN_KEY, token)
}

function clear() {
  state.token = null
  state.user = null
  localStorage.removeItem(TOKEN_KEY)
}

let restoring = null
/** La pornire: daca avem un token salvat, aflam cine e utilizatorul (sau il stergem daca a expirat). */
function restore() {
  if (state.loaded) return Promise.resolve()
  restoring ||= (async () => {
    if (state.token) {
      try {
        state.user = await authApi.me()
      } catch (e) {
        if (e?.response?.status === 401) clear()
        else throw e
      }
    }
    state.loaded = true
  })().finally(() => { restoring = null })
  return restoring
}

async function login(email, password) {
  saveLogin(await authApi.login({ email, password }))
}

async function register(body) {
  saveLogin(await authApi.register(body))
}

async function logout() {
  try {
    if (state.token) await authApi.logout()
  } catch (e) {
    /* chiar daca serverul nu raspunde, iesim local */
  }
  clear()
}

function setUser(user) {
  state.user = user
}

export function useSession() {
  return { session: state, currentUser, currency, isAdmin, restore, login, register, logout, clear, setUser }
}
