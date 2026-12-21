import Keycloak from 'keycloak-js'
import { reactive } from 'vue'

export const keycloak = new Keycloak({
  url: import.meta.env.VITE_KEYCLOAK_URL,
  realm: import.meta.env.VITE_KEYCLOAK_REALM,
  clientId: import.meta.env.VITE_KEYCLOAK_CLIENT
})

export const session = reactive({ expired: false })

export async function initKeycloak() {
  await keycloak.init({ onLoad: 'check-sso', pkceMethod: 'S256', checkLoginIframe: false })
  if (!keycloak.authenticated) {
    await keycloak.login()
  }
  setInterval(refreshToken, 30000)
}

export async function refreshToken() {
  try {
    await keycloak.updateToken(60)
  } catch {
    session.expired = true
  }
}

export function login() {
  keycloak.login()
}

export function logout() {
  keycloak.logout({ redirectUri: window.location.origin })
}
