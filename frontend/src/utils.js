export const MONTHS = ['Ianuarie', 'Februarie', 'Martie', 'Aprilie', 'Mai', 'Iunie', 'Iulie',
  'August', 'Septembrie', 'Octombrie', 'Noiembrie', 'Decembrie']

export const ACCOUNT_TYPES = [
  { value: 'CHECKING', title: 'Cont curent', icon: 'mdi-bank' },
  { value: 'SAVINGS', title: 'Economii', icon: 'mdi-piggy-bank' },
  { value: 'CASH', title: 'Numerar', icon: 'mdi-cash' },
  { value: 'CREDIT_CARD', title: 'Card de credit', icon: 'mdi-credit-card' },
]

export const FREQUENCIES = [
  { value: 'WEEKLY', title: 'Saptamanal' },
  { value: 'MONTHLY', title: 'Lunar' },
  { value: 'YEARLY', title: 'Anual' },
]

export const TX_TYPES = [
  { value: 'EXPENSE', title: 'Cheltuiala' },
  { value: 'INCOME', title: 'Venit' },
]

export const NOTIFICATION_META = {
  BUDGET_WARNING: { icon: 'mdi-alert', color: 'warning' },
  BUDGET_EXCEEDED: { icon: 'mdi-alert-octagon', color: 'error' },
  PAYMENT_DUE: { icon: 'mdi-calendar-clock', color: 'info' },
  PAYMENT_PROCESSED: { icon: 'mdi-check-circle', color: 'success' },
  PAYMENT_FAILED: { icon: 'mdi-close-circle', color: 'error' },
  GOAL_REACHED: { icon: 'mdi-trophy', color: 'success' },
  INFO: { icon: 'mdi-information', color: 'primary' },
}

export function label(list, value) {
  return list.find((x) => x.value === value)?.title ?? value
}

export function money(value, currency = 'RON') {
  const n = Number(value ?? 0)
  try {
    return new Intl.NumberFormat('ro-RO', { style: 'currency', currency }).format(n)
  } catch {
    return `${n.toFixed(2)} ${currency}`
  }
}

export function date(value) {
  if (!value) return ''
  const [y, m, d] = String(value).slice(0, 10).split('-')
  return `${d}.${m}.${y}`
}

export function dateTime(value) {
  if (!value) return ''
  const d = new Date(value)
  return d.toLocaleString('ro-RO', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' })
}

/** Data de azi in format ISO (YYYY-MM-DD), in fusul orar local. */
export function today() {
  const d = new Date()
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}

/** Plural corect in romana: 1 tranzactie, 5 tranzactii, 20 de tranzactii. */
export function plural(n, one, many) {
  if (n === 1) return `1 ${one}`
  const rest = Math.abs(n) % 100
  return n !== 0 && (rest === 0 || rest >= 20) ? `${n} de ${many}` : `${n} ${many}`
}

export function monthName(month) {
  return MONTHS[month - 1]
}

export function budgetColor(state) {
  return state === 'EXCEEDED' ? 'error' : state === 'WARNING' ? 'warning' : 'success'
}

/** Markdown minimal pentru textele AI: escape la HTML, apoi **ingrosat** si *italic*. */
export function simpleMarkdown(text) {
  const escaped = String(text ?? '')
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  return escaped
    .replace(/\*\*(.+?)\*\*/g, '<b>$1</b>')
    .replace(/(^|[^*])\*([^*\n]+)\*/g, '$1<i>$2</i>')
}
