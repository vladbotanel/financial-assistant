import { reactive, onMounted, onBeforeUnmount } from 'vue'
import { Client } from '@stomp/stompjs'
import { BACKEND_URL } from '../api/http'

/**
 * Conexiunea WebSocket (STOMP) cu serverul.
 * - /topic/users/{id}/notifications -> notificari noi (alerta de buget, plata procesata, obiectiv atins...)
 * - /topic/users/{id}/updates       -> evenimente de tip "s-au schimbat datele" (TRANSACTION_CREATED etc.)
 */
export const live = reactive({ connected: false, lastEvent: null })

const updateListeners = new Set()
const notificationListeners = new Set()
let client = null

export function connectLive(userId, token) {
  disconnectLive()
  if (!userId || !token) return
  client = new Client({
    brokerURL: BACKEND_URL.replace(/^http/, 'ws') + '/ws',
    reconnectDelay: 5000,
    connectHeaders: { Authorization: `Bearer ${token}` }, // serverul accepta doar clienti autentificati
    onConnect: () => {
      live.connected = true
      client.subscribe(`/topic/users/${userId}/notifications`, (msg) => {
        const notification = JSON.parse(msg.body)
        notificationListeners.forEach((fn) => fn(notification))
      })
      client.subscribe(`/topic/users/${userId}/updates`, (msg) => {
        const event = JSON.parse(msg.body)
        live.lastEvent = event
        updateListeners.forEach((fn) => fn(event))
      })
    },
    onWebSocketClose: () => { live.connected = false },
  })
  client.activate()
}

export function disconnectLive() {
  if (client) {
    client.deactivate()
    client = null
  }
  live.connected = false
}

export function onLiveNotification(fn) {
  notificationListeners.add(fn)
  return () => notificationListeners.delete(fn)
}

export function onLiveUpdate(fn) {
  updateListeners.add(fn)
  return () => updateListeners.delete(fn)
}

/** Reincarca datele paginii cand serverul anunta o modificare (cu debounce, ca sa nu facem 5 cereri la rand). */
export function useLiveRefresh(reload) {
  let timer = null
  let off = null
  onMounted(() => {
    off = onLiveUpdate(() => {
      clearTimeout(timer)
      timer = setTimeout(reload, 300)
    })
  })
  onBeforeUnmount(() => {
    clearTimeout(timer)
    off?.()
  })
}
