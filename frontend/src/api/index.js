import http, { clean } from './http'

const data = (p) => p.then((r) => r.data)

function crud(path) {
  return {
    list: (params) => data(http.get(path, { params: clean(params || {}) })),
    get: (id) => data(http.get(`${path}/${id}`)),
    create: (body) => data(http.post(path, body)),
    update: (id, body) => data(http.put(`${path}/${id}`, body)),
    remove: (id) => data(http.delete(`${path}/${id}`)),
  }
}

export const usersApi = crud('/users')

export const authApi = {
  login: (body) => data(http.post('/auth/login', body)),
  register: (body) => data(http.post('/auth/register', body)),
  me: () => data(http.get('/auth/me')),
  logout: () => data(http.post('/auth/logout')),
}
export const accountsApi = crud('/accounts')
export const categoriesApi = crud('/categories')
export const transactionsApi = crud('/transactions')
export const transfersApi = crud('/transfers')

export const budgetsApi = {
  ...crud('/budgets'),
  status: (userId, year, month) => data(http.get('/budgets/status', { params: clean({ userId, year, month }) })),
  copy: (body) => data(http.post('/budgets/copy', body)),
}

export const goalsApi = {
  ...crud('/goals'),
  contributions: (id) => data(http.get(`/goals/${id}/contributions`)),
  contribute: (id, body) => data(http.post(`/goals/${id}/contributions`, body)),
  removeContribution: (id, contributionId) => data(http.delete(`/goals/${id}/contributions/${contributionId}`)),
}

export const recurringApi = {
  ...crud('/recurring-payments'),
  upcoming: (userId, days = 30) => data(http.get('/recurring-payments/upcoming', { params: { userId, days } })),
  process: (date) => data(http.post('/recurring-payments/process', null, { params: clean({ date }) })),
}

export const notificationsApi = {
  list: (userId, unreadOnly = false) => data(http.get('/notifications', { params: { userId, unreadOnly } })),
  unreadCount: (userId) => data(http.get('/notifications/unread-count', { params: { userId } })),
  create: (body) => data(http.post('/notifications', body)),
  markRead: (id) => data(http.patch(`/notifications/${id}/read`)),
  markAllRead: (userId) => data(http.patch('/notifications/read-all', null, { params: { userId } })),
  remove: (id) => data(http.delete(`/notifications/${id}`)),
}

export const reportsApi = {
  dashboard: (userId) => data(http.get('/reports/dashboard', { params: { userId } })),
  monthly: (userId, year, month) => data(http.get('/reports/monthly', { params: clean({ userId, year, month }) })),
  trend: (userId, months = 6) => data(http.get('/reports/trend', { params: { userId, months } })),
  balanceHistory: (userId, from, to) =>
    data(http.get('/reports/balance-history', { params: clean({ userId, from, to }) })),
}

export const aiApi = {
  status: () => data(http.get('/ai/status')),
  categorize: (body) => data(http.post('/ai/categorize', body)),
  insights: (userId, year, month) => data(http.get('/ai/insights', { params: clean({ userId, year, month }) })),
  chat: (body) => data(http.post('/ai/chat', body)),
}
