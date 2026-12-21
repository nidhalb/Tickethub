import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import { initKeycloak } from './keycloak'
import { loadMe } from './user'
import './style.css'

async function start() {
  await initKeycloak()
  try {
    await loadMe()
  } catch (e) {
    document.getElementById('app').textContent = 'Impossible de charger votre compte : ' + e.message
    return
  }
  createApp(App).use(router).mount('#app')
}

start()
