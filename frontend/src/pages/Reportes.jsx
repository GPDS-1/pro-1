import { useEffect, useState } from 'react'
import { api } from '../api/client'
import Aviso from '../components/Aviso'
import { etiqueta, fmtMoney, hoyISO } from '../utils'

export default function Reportes() {
  const [desde, setDesde] = useState(hoyISO(-6))
  const [hasta, setHasta] = useState(hoyISO())
  const [r, setR] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    api.get(`/reportes/resumen?desde=${desde}&hasta=${hasta}`).then(setR).catch((e) => setError(e.message))
  }, [desde, hasta])

  const maxDia = r ? Math.max(1, ...r.porDia.map((d) => Number(d.total))) : 1

  return (
    <div>
      <header className="pagina-cabecera">
        <h1>Reportes</h1>
        <div className="filtros">
          <label>Desde <input type="date" value={desde} onChange={(e) => setDesde(e.target.value)} /></label>
          <label>Hasta <input type="date" value={hasta} onChange={(e) => setHasta(e.target.value)} /></label>
        </div>
      </header>
      <Aviso onClose={() => setError('')}>{error}</Aviso>
      {r && (
        <>
          <div className="kpis">
            <div className="kpi"><small>Vendido</small><strong>{fmtMoney(r.totalVendido)}</strong></div>
            <div className="kpi"><small>Ventas</small><strong>{r.numeroVentas}</strong></div>
            <div className="kpi"><small>Ticket promedio</small><strong>{fmtMoney(r.ticketPromedio)}</strong></div>
            <div className="kpi"><small>Canceladas</small><strong>{r.ventasCanceladas}</strong></div>
            <div className="kpi"><small>Insumos bajo stock</small><strong className={r.insumosBajoStock ? 'texto-bad' : ''}>{r.insumosBajoStock}</strong></div>
            <div className="kpi"><small>Pedidos en curso</small><strong>{r.pedidosEnCurso}</strong></div>
          </div>

          <section className="tarjeta">
            <h2>Ventas por día</h2>
            <div className="barras" role="img" aria-label="Total vendido por día">
              {r.porDia.map((d) => (
                <div key={d.fecha} className="barra-col" title={`${d.fecha}: ${fmtMoney(d.total)} (${d.ventas} ventas)`}>
                  <span className="barra-valor">{Number(d.total) > 0 ? fmtMoney(d.total).replace('.00', '') : ''}</span>
                  <div className="barra" style={{ height: `${(Number(d.total) / maxDia) * 100}%` }} />
                  <small>{new Date(d.fecha + 'T12:00').toLocaleDateString('es-MX', { weekday: 'short', day: 'numeric' })}</small>
                </div>
              ))}
            </div>
          </section>

          <div className="dos-columnas">
            <section className="tarjeta">
              <h2>Productos más vendidos</h2>
              <table>
                <thead><tr><th>Producto</th><th className="num">Unidades</th><th className="num">Total</th></tr></thead>
                <tbody>
                  {r.topProductos.map((p) => (
                    <tr key={p.producto}><td>{p.producto}</td><td className="num">{p.cantidad}</td><td className="num">{fmtMoney(p.total)}</td></tr>
                  ))}
                  {r.topProductos.length === 0 && <tr><td colSpan="3" className="tenue">Sin ventas.</td></tr>}
                </tbody>
              </table>
            </section>
            <section className="tarjeta">
              <Grupo titulo="Por tipo" filas={r.porTipo} />
              <Grupo titulo="Por método de pago" filas={r.porMetodoPago} />
              <Grupo titulo="Por cajero" filas={r.porCajero} />
            </section>
          </div>
        </>
      )}
    </div>
  )
}

function Grupo({ titulo, filas }) {
  return (
    <>
      <h3>{titulo}</h3>
      <table>
        <tbody>
          {filas.map((g) => (
            <tr key={g.nombre}><td>{etiqueta(g.nombre)}</td><td className="num">{g.ventas}</td><td className="num">{fmtMoney(g.total)}</td></tr>
          ))}
          {filas.length === 0 && <tr><td className="tenue">—</td></tr>}
        </tbody>
      </table>
    </>
  )
}
