import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './context/AuthContext'
import Layout from './components/Layout'
import Login from './pages/Login'
import PuntoVenta from './pages/PuntoVenta'
import Ventas from './pages/Ventas'
import Menu from './pages/Menu'
import Inventario from './pages/Inventario'
import Pedidos from './pages/Pedidos'
import Reportes from './pages/Reportes'
import Usuarios from './pages/Usuarios'

function SoloGerente({ children }) {
  const { esGerente } = useAuth()
  return esGerente ? children : <Navigate to="/venta" replace />
}

export default function App() {
  const { usuario, cargando } = useAuth()
  if (cargando) return <div className="cargando-pantalla">Cargando…</div>
  if (!usuario) return <Login />

  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/venta" element={<PuntoVenta />} />
        <Route path="/ventas" element={<Ventas />} />
        <Route path="/menu" element={<SoloGerente><Menu /></SoloGerente>} />
        <Route path="/inventario" element={<SoloGerente><Inventario /></SoloGerente>} />
        <Route path="/pedidos" element={<SoloGerente><Pedidos /></SoloGerente>} />
        <Route path="/reportes" element={<SoloGerente><Reportes /></SoloGerente>} />
        <Route path="/usuarios" element={<SoloGerente><Usuarios /></SoloGerente>} />
        <Route path="*" element={<Navigate to="/venta" replace />} />
      </Route>
    </Routes>
  )
}
