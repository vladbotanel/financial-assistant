import axios from 'axios'

export const BACKEND_URL = import.meta.env.VITE_API_URL || 'http://localhost:8083'

const http = axios.create({ baseURL: `${BACKEND_URL}/api`, timeout: 180000 })

export const TOKEN_KEY = 'authToken'

// fiecare cerere trimite tokenul de login
http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

// sesiune expirata / token invalid -> anuntam aplicatia sa trimita utilizatorul la login
http.interceptors.response.use(undefined, (error) => {
  const url = error?.config?.url || ''
  if (error?.response?.status === 401 && !url.startsWith('/auth/')) {
    window.dispatchEvent(new Event('auth-expired'))
  }
  return Promise.reject(error)
})

/** Transforma raspunsul de eroare al backend-ului (ApiError) intr-un mesaj lizibil. */
export function errorMessage(error) {
  const data = error?.response?.data
  if (data?.fields && Object.keys(data.fields).length) {
    return Object.entries(data.fields).map(([field, msg]) => `${field}: ${msg}`).join('; ')
  }
  if (data?.message) return data.message
  if (error?.code === 'ERR_NETWORK') return 'Serverul nu raspunde. Este pornit backend-ul pe portul 8083?'
  return error?.message || 'Eroare necunoscuta'
}

/** Scoate din parametri valorile goale, ca sa nu trimitem ?q=&type= la server. */
export function clean(params) {
  return Object.fromEntries(Object.entries(params).filter(([, v]) => v !== null && v !== undefined && v !== ''))
}

export default http
