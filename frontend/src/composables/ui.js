import { reactive } from 'vue'
import { errorMessage } from '../api/http'

export const toastState = reactive({ show: false, text: '', color: 'success', icon: null })
export const confirmState = reactive({ show: false, title: '', text: '', resolve: null })

export function toast(text, color = 'success', icon = null) {
  Object.assign(toastState, { show: true, text, color, icon })
}

export function toastError(error) {
  toast(errorMessage(error), 'error', 'mdi-alert-circle')
}

/** Dialog de confirmare: `if (await confirm('Stergi?', '...')) ...` */
export function confirm(title, text = '') {
  return new Promise((resolve) => {
    Object.assign(confirmState, { show: true, title, text, resolve })
  })
}

export function answerConfirm(value) {
  confirmState.show = false
  confirmState.resolve?.(value)
  confirmState.resolve = null
}
