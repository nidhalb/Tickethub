import { keycloak, refreshToken } from './keycloak'

export async function api(method, url, body) {
  await refreshToken()

  const response = await fetch('/api' + url, {
    method,
    headers: {
      Authorization: 'Bearer ' + keycloak.token,
      'Content-Type': 'application/json'
    },
    body: body ? JSON.stringify(body) : undefined
  })

  if (response.status === 204) {
    return null
  }
  const data = await response.json().catch(() => null)
  if (!response.ok) {
    throw new Error(data?.message || 'Erreur ' + response.status)
  }
  return data
}
