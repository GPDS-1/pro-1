import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { etiqueta } from '../utils'
import {
  IconoRecibo,
  IconoLista,
  IconoCafe,
  IconoCaja,
  IconoCamion,
  IconoGrafica,
  IconoUsuario,
} from './Iconos'

const MENU = [
  { to: '/venta', texto: 'Punto de venta', Icono: IconoRecibo },
  { to: '/ventas', texto: 'Ventas y entregas', Icono: IconoLista },
  { to: '/menu', texto: 'Menú', Icono: IconoCafe, gerente: true },
  { to: '/inventario', texto: 'Inventario', Icono: IconoCaja, gerente: true },
  { to: '/pedidos', texto: 'Pedidos a Tienda', Icono: IconoCamion, gerente: true },
  { to: '/reportes', texto: 'Reportes', Icono: IconoGrafica, gerente: true },
  { to: '/usuarios', texto: 'Usuarios', Icono: IconoUsuario, gerente: true },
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
              <m.Icono className="icono-menu" />
              <span>{m.texto}</span>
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
