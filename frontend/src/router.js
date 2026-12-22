import { createRouter, createWebHistory } from 'vue-router'
import { user } from './user'
import DashboardView from './views/DashboardView.vue'
import ProfileView from './views/ProfileView.vue'
import ForbiddenView from './views/ForbiddenView.vue'
import TicketsView from './views/TicketsView.vue'

const routes = [
  { path: '/', component: DashboardView },
  { path: '/tickets', component: TicketsView },
  { path: '/profile', component: ProfileView },
  { path: '/forbidden', component: ForbiddenView },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const roles = to.meta.roles
  if (roles && !roles.some((role) => user.me.roles.includes(role))) {
    return '/forbidden'
  }
})

export default router
