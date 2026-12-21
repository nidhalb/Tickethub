import { reactive } from 'vue'
import { api } from './api'

export const user = reactive({ me: null })

export async function loadMe() {
  user.me = await api('GET', '/me')
}

export function hasRole(role) {
  return user.me?.roles.includes(role)
}

export function hasPermission(permission) {
  return user.me?.permissions.includes(permission)
}
