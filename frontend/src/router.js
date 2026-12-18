import { createRouter, createWebHistory } from 'vue-router'
import { useSession } from './composables/session'

export const NAV_ITEMS = [
  { path: '/', name: 'dashboard', title: 'Panou principal', icon: 'mdi-view-dashboard', component: () => import('./views/DashboardView.vue') },
  { path: '/tranzactii', name: 'transactions', title: 'Tranzactii', icon: 'mdi-swap-vertical', component: () => import('./views/TransactionsView.vue') },
  { path: '/conturi', name: 'accounts', title: 'Conturi', icon: 'mdi-wallet', component: () => import('./views/AccountsView.vue') },
  { path: '/transferuri', name: 'transfers', title: 'Transferuri', icon: 'mdi-bank-transfer', component: () => import('./views/TransfersView.vue') },
  { path: '/bugete', name: 'budgets', title: 'Bugete', icon: 'mdi-chart-donut', component: () => import('./views/BudgetsView.vue') },
  { path: '/obiective', name: 'goals', title: 'Obiective de economisire', icon: 'mdi-flag-checkered', component: () => import('./views/GoalsView.vue') },
  { path: '/plati-recurente', name: 'recurring', title: 'Plati recurente', icon: 'mdi-calendar-sync', component: () => import('./views/RecurringView.vue') },
  { path: '/rapoarte', name: 'reports', title: 'Rapoarte', icon: 'mdi-chart-bar', component: () => import('./views/ReportsView.vue') },
  { path: '/asistent', name: 'assistant', title: 'Asistent AI', icon: 'mdi-robot', component: () => import('./views/AssistantView.vue') },
  { path: '/categorii', name: 'categories', title: 'Categorii', icon: 'mdi-shape', component: () => import('./views/CategoriesView.vue') },
  { path: '/notificari', name: 'notifications', title: 'Notificari', icon: 'mdi-bell', component: () => import('./views/NotificationsView.vue') },
  { path: '/utilizatori', name: 'users', title: 'Utilizatori', icon: 'mdi-account-multiple', component: () => import('./views/UsersView.vue'), admin: true },
]

const router = createRouter({
  history: createWebHistory(),
  routes: [
    ...NAV_ITEMS.map(({ path, name, component, title, admin }) => ({ path, name, component, meta: { title, admin } })),
    { path: '/login', name: 'login', component: () => import('./views/LoginView.vue'), meta: { title: 'Autentificare', public: true } },
    { path: '/inregistrare', name: 'register', component: () => import('./views/RegisterView.vue'), meta: { title: 'Cont nou', public: true } },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

// Fara login vezi doar paginile de autentificare / inregistrare; pagina Utilizatori e doar pentru admin.
router.beforeEach(async (to) => {
  const { session, isAdmin, restore } = useSession()
  try {
    await restore()
  } catch (e) {
    return true // serverul nu raspunde: App.vue arata mesajul de eroare
  }
  if (to.meta.public) return session.user ? { path: '/' } : true
  if (!session.user) return { path: '/login', query: to.fullPath !== '/' ? { next: to.fullPath } : {} }
  if (to.meta.admin && !isAdmin.value) return { path: '/' }
  return true
})

// Daca o pagina nu se poate incarca (ex: s-a recompilat aplicatia cat tab-ul era deschis),
// reincarcam o singura data pagina ceruta in loc sa ramana ecranul gol.
router.onError((error, to) => {
  const chunkFailed = /dynamically imported module|Importing a module script failed/i.test(error?.message ?? '')
  if (chunkFailed && sessionStorage.getItem('reloadedFor') !== to.fullPath) {
    sessionStorage.setItem('reloadedFor', to.fullPath)
    window.location.assign(to.fullPath)
  }
})
router.afterEach(() => sessionStorage.removeItem('reloadedFor'))

export default router
