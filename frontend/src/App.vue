<script setup>
import { ref } from 'vue'
import { session, login, logout } from './keycloak'
import { user } from './user'

const MENU = {
  DASHBOARD: { label: 'Tableau de bord', path: '/' },
  TEAMS: { label: 'Équipes', path: '/teams' },
  MY_TEAM: { label: 'Mon équipe', path: '/my-team' },
  TICKETS: { label: 'Tickets', path: '/tickets' },
  PROFILE: { label: 'Profil', path: '/profile' }
}

const menuOpen = ref(false)
</script>

<template>
  <div v-if="session.expired" class="expired">
    <p>Votre session a expiré. Veuillez vous reconnecter.</p>
    <button @click="login">Se reconnecter</button>
  </div>

  <template v-else>
    <header>
      <strong>TicketHub</strong>
      <button class="burger" @click="menuOpen = !menuOpen">☰</button>
      <nav :class="{ open: menuOpen }" @click="menuOpen = false">
        <RouterLink v-for="menu in user.me.menus" :key="menu" :to="MENU[menu].path">
          {{ MENU[menu].label }}
        </RouterLink>
        <button class="logout" @click="logout">Déconnexion</button>
      </nav>
    </header>

    <main>
      <RouterView />
    </main>
  </template>
</template>
