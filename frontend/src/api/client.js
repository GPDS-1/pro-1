// Cliente HTTP de la Cafetería. La API está en el mismo dominio: /pro-1-api/...
const API_BASE = import.meta.env.VITE_API_BASE || '/pro-1-api'
// En test se usa otra llave para no mezclar la sesión con prod (mismo dominio = mismo localStorage)
const TOKEN_KEY = import.meta.env.VITE_TOKEN_KEY || 'pro1.token'

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (t) => localStorage.setItem(TOKEN_KEY, t),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

let onUnauthorized = () => {}
export function setUnauthorizedHandler(fn) {
  onUnauthorized = fn
}

export class ApiError extends Error {
  constructor(status, message) {
    super(message)
    this.status = status
  }
}

async function request(method, path, body) {
  const headers = { Accept: 'application/json' }
  const token = tokenStore.get()
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  let res
  try {
    res = await fetch(`${API_BASE}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, 'No hay conexión con el servidor')
  }

  if (res.status === 401 && path !== '/auth/login') {
    onUnauthorized()
    throw new ApiError(401, 'Tu sesión expiró, vuelve a iniciar sesión')
  }
  const text = await res.text()
  const data = text ? safeJson(text) : null
  if (!res.ok) {
    const msg =
      (data && (data.error || data.message)) ||
      (res.status === 403 ? 'No tienes permiso para esta acción' : `Error ${res.status}`)
    throw new ApiError(res.status, msg)
  }
  return data
}

function safeJson(t) {
  try {
    return JSON.parse(t)
  } catch {
    return { error: t }
  }
}

export const api = {
  get: (p) => request('GET', p),
  post: (p, b) => request('POST', p, b ?? {}),
  put: (p, b) => request('PUT', p, b),
  del: (p) => request('DELETE', p),
}
