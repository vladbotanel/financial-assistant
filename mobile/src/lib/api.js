/** Client HTTP pentru backend-ul Spring Boot. Adresa serverului se seteaza din ecranul Setari. */
let baseUrl = 'http://localhost:8083';

export function setBaseUrl(url) {
  baseUrl = String(url || '').trim().replace(/\/+$/, '');
}

export function getBaseUrl() {
  return baseUrl;
}

async function request(method, path, { params, body, timeoutMs = 120000 } = {}) {
  const query = params
    ? '?' + new URLSearchParams(
      Object.entries(params).filter(([, v]) => v !== null && v !== undefined && v !== ''),
    ).toString()
    : '';
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  let res;
  try {
    res = await fetch(`${baseUrl}/api${path}${query}`, {
      method,
      headers: body ? { 'Content-Type': 'application/json' } : undefined,
      body: body ? JSON.stringify(body) : undefined,
      signal: controller.signal,
    });
  } catch (e) {
    throw new Error(`Nu ma pot conecta la ${baseUrl}. Verifica adresa serverului din Setari.`);
  } finally {
    clearTimeout(timer);
  }
  if (!res.ok) {
    let message = `Eroare ${res.status}`;
    try {
      const data = await res.json();
      if (data.fields && Object.keys(data.fields).length) {
        message = Object.entries(data.fields).map(([k, v]) => `${k}: ${v}`).join('; ');
      } else if (data.message) {
        message = data.message;
      }
    } catch {
      /* raspuns fara JSON */
    }
    throw new Error(message);
  }
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

export const api = {
  users: () => request('GET', '/users'),
  dashboard: (userId) => request('GET', '/reports/dashboard', { params: { userId } }),
  accounts: (userId) => request('GET', '/accounts', { params: { userId } }),
  categories: (userId, type) => request('GET', '/categories', { params: { userId, type } }),
  transactions: (params) => request('GET', '/transactions', { params }),
  createTransaction: (body) => request('POST', '/transactions', { body }),
  deleteTransaction: (id) => request('DELETE', `/transactions/${id}`),
  suggestCategory: (body) => request('POST', '/ai/categorize', { body }),
  aiStatus: () => request('GET', '/ai/status'),
  chat: (body) => request('POST', '/ai/chat', { body, timeoutMs: 180000 }),
  budgetStatus: (userId, year, month) => request('GET', '/budgets/status', { params: { userId, year, month } }),
  notifications: (userId) => request('GET', '/notifications', { params: { userId } }),
  unreadCount: (userId) => request('GET', '/notifications/unread-count', { params: { userId } }),
  markRead: (id) => request('PATCH', `/notifications/${id}/read`),
  markAllRead: (userId) => request('PATCH', '/notifications/read-all', { params: { userId } }),
};
