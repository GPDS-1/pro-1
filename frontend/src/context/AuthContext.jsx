import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { api, setUnauthorizedHandler, tokenStore } from '../api/client'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [usuario, setUsuario] = useState(null)
  const [cargando, setCargando] = useState(true)

  const logout = useCallback(() => {
    tokenStore.clear()
    setUsuario(null)
  }, [])

  useEffect(() => {
    setUnauthorizedHandler(logout)
    if (!tokenStore.get()) {
      setCargando(false)
      return
    }
    api
      .get('/auth/me')
      .then(setUsuario)
      .catch(() => logout())
      .finally(() => setCargando(false))
  }, [logout])

  const login = async (username, password) => {
    const res = await api.post('/auth/login', { username, password })
    tokenStore.set(res.token)
    setUsuario(res.usuario)
    return res.usuario
  }

  // El superadmin ve todo lo del gerente y además puede eliminar registros
  const esSuperadmin = usuario?.rol === 'SUPERADMIN'
  const esGerente = usuario?.rol === 'GERENTE' || esSuperadmin

  return (
    <AuthContext.Provider value={{ usuario, cargando, login, logout, esGerente, esSuperadmin }}>
      {children}
    </AuthContext.Provider>
  )
}

export const useAuth = () => useContext(AuthContext)
