export const COLORS = {
  primary: '#1E6F5C',
  primaryLight: '#E3F1EC',
  background: '#F4F6F5',
  card: '#FFFFFF',
  text: '#1D2522',
  muted: '#6B7772',
  border: '#E2E7E5',
  success: '#2E7D32',
  warning: '#E59400',
  error: '#D32F2F',
};

export const MONTHS = ['Ianuarie', 'Februarie', 'Martie', 'Aprilie', 'Mai', 'Iunie', 'Iulie',
  'August', 'Septembrie', 'Octombrie', 'Noiembrie', 'Decembrie'];

/** 1234.5 -> "1.234,50 RON" (formatare manuala, ca sa arate la fel pe Android, iOS si web). */
export function money(value, currency = 'RON') {
  const n = Number(value ?? 0);
  const [int, dec] = Math.abs(n).toFixed(2).split('.');
  return `${n < 0 ? '-' : ''}${int.replace(/\B(?=(\d{3})+(?!\d))/g, '.')},${dec} ${currency}`;
}

export function date(value) {
  if (!value) return '';
  const [y, m, d] = String(value).slice(0, 10).split('-');
  return `${d}.${m}.${y}`;
}

export function dateTime(value) {
  if (!value) return '';
  const [d, t] = String(value).split('T');
  return `${date(d)} ${String(t || '').slice(0, 5)}`;
}

export function today() {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

export function budgetColor(state) {
  return state === 'EXCEEDED' ? COLORS.error : state === 'WARNING' ? COLORS.warning : COLORS.success;
}

export const NOTIFICATION_ICONS = {
  BUDGET_WARNING: { icon: 'alert', color: COLORS.warning },
  BUDGET_EXCEEDED: { icon: 'alert-octagon', color: COLORS.error },
  PAYMENT_DUE: { icon: 'calendar-clock', color: '#1976D2' },
  PAYMENT_PROCESSED: { icon: 'check-circle', color: COLORS.success },
  PAYMENT_FAILED: { icon: 'close-circle', color: COLORS.error },
  GOAL_REACHED: { icon: 'trophy', color: COLORS.success },
  INFO: { icon: 'information', color: COLORS.primary },
};
