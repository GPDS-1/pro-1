import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { etiqueta } from '../utils'

const MENU = [
  { to: '/venta', texto: 'Punto de venta', icono: '🧾' },
  { to: '/ventas', texto: 'Ventas y entregas', icono: '📋' },
  { to: '/menu', texto: 'Menú', icono: '☕', gerente: true },
  { to: '/inventario', texto: 'Inventario', icono: '📦', gerente: true },
  { to: '/pedidos', texto: 'Pedidos a Tienda', icono: '🚚', gerente: true },
  { to: '/reportes', texto: 'Reportes', icono: '📈', gerente: true },
  { to: '/usuarios', texto: 'Usuarios', icono: '👤', gerente: true },
]

export default function Layout() {
  const { usuario, logout, esGerente } = useAuth()
  return (
    <div className="app">
      <aside className="lateral">
        <div className="marca">
          <img src={`${import.meta.env.BASE_URL}cafe.svg`} alt="" width="32" height="32" />
          <div>
            <strong>Cafetería</strong>
            <small>pro-1</small>
          </div>
        </div>
        <nav>
          {MENU.filter((m) => !m.gerente || esGerente).map((m) => (
            <NavLink key={m.to} to={m.to} className={({ isActive }) => (isActive ? 'activo' : '')}>
              <span aria-hidden="true">{m.icono}</span> {m.texto}
            </NavLink>
          ))}
        </nav>
        <div className="sesion">
          <div>
            <strong>{usuario?.nombre}</strong>
            <small>{etiqueta(usuario?.rol)}</small>
          </div>
          <button className="btn btn-sec btn-chico" onClick={logout}>Salir</button>
        </div>
      </aside>
      <main className="contenido">
        <Outlet />
      </main>
    </div>
  )
}
