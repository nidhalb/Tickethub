import { createRouter, createWebHistory } from 'vue-router'
import { user } from './user'
import DashboardView from './views/DashboardView.vue'
import ProfileView from './views/ProfileView.vue'
import ForbiddenView from './views/ForbiddenView.vue'
import TicketsView from './views/TicketsView.vue'
import TeamsView from './views/TeamsView.vue'
import TeamView from './views/TeamView.vue'

const routes = [
  { path: '/', component: DashboardView },
  { path: '/tickets', component: TicketsView },
  { path: '/teams', component: TeamsView, meta: { roles: ['super_user'] } },
  { path: '/teams/:id', component: TeamView, props: true, meta: { roles: ['super_user'] } },
  { path: '/my-team', component: TeamView, meta: { roles: ['team_admin'] } },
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
