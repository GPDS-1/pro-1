import { useCallback, useEffect, useState } from 'react'
import { api } from '../api/client'
import { useAuth } from '../context/AuthContext'
import Aviso from '../components/Aviso'
import Badge from '../components/Badge'
import Modal from '../components/Modal'
import { etiqueta, fmtFecha, fmtMoney, hoyISO } from '../utils'

export default function Ventas() {
  const { esGerente } = useAuth()
  const [desde, setDesde] = useState(hoyISO())
  const [hasta, setHasta] = useState(hoyISO())
  const [ventas, setVentas] = useState([])
  const [activas, setActivas] = useState([])
  const [detalle, setDetalle] = useState(null)
  const [error, setError] = useState('')

  const cargar = useCallback(() => {
    api.get(`/ventas?desde=${desde}&hasta=${hasta}`).then(setVentas).catch((e) => setError(e.message))
    api.get('/ventas/entregas-activas').then(setActivas).catch(() => {})
  }, [desde, hasta])

  useEffect(() => {
    cargar()
    // Las entregas cambian por webhook de Repartidores: refrescar cada 15 s
    const t = setInterval(cargar, 15000)
    return () => clearInterval(t)
  }, [cargar])

  const accion = async (fn) => {
    setError('')
    try {
      const v = await fn()
      setDetalle(v)
      cargar()
    } catch (e) {
      setError(e.message)
    }
  }

  const total = ventas.filter((v) => v.estado === 'PAGADA').reduce((s, v) => s + Number(v.total), 0)

  return (
    <div>
      <header className="pagina-cabecera">
        <h1>Ventas y entregas</h1>
      </header>
      <Aviso onClose={() => setError('')}>{error}</Aviso>

      <section className="tarjeta">
        <h2>Entregas en curso <small className="tenue">(se actualizan solas)</small></h2>
        {activas.length === 0 ? (
          <p className="tenue">No hay entregas pendientes.</p>
        ) : (
          <div className="entregas">
            {activas.map((v) => (
              <button key={v.id} className="entrega" onClick={() => setDetalle(v)}>
                <div><strong>#{v.id}</strong> · {v.destino}</div>
                <Badge estado={v.estadoEntrega} />
                <small className="tenue">{fmtFecha(v.fecha)}</small>
              </button>
            ))}
          </div>
        )}
      </section>

      <section className="tarjeta">
        <div className="filtros">
          <label>Desde <input type="date" value={desde} onChange={(e) => setDesde(e.target.value)} /></label>
          <label>Hasta <input type="date" value={hasta} onChange={(e) => setHasta(e.target.value)} /></label>
          <div className="filtros-total">{ventas.length} ventas · <strong>{fmtMoney(total)}</strong></div>
        </div>
        <div className="tabla-envoltura">
          <table>
            <thead>
              <tr><th>#</th><th>Fecha</th><th>Cajero</th><th>Tipo</th><th>Pago</th><th>Estado</th><th className="num">Total</th></tr>
            </thead>
            <tbody>
              {ventas.map((v) => (
                <tr key={v.id} className="clic" onClick={() => setDetalle(v)}>
                  <td>{v.id}</td>
                  <td>{fmtFecha(v.fecha)}</td>
                  <td>{v.cajero}</td>
                  <td>{etiqueta(v.tipo)} {v.tipo === 'ENTREGA' && <Badge estado={v.estadoEntrega} />}</td>
                  <td>{etiqueta(v.metodoPago)}</td>
                  <td><Badge estado={v.estado} /></td>
                  <td className="num">{fmtMoney(v.total)}</td>
                </tr>
              ))}
              {ventas.length === 0 && <tr><td colSpan="7" className="tenue">Sin ventas en el periodo.</td></tr>}
            </tbody>
          </table>
        </div>
      </section>

      {detalle && (
        <Modal titulo={`Venta #${detalle.id}`} onClose={() => setDetalle(null)}>
          <p className="tenue">{fmtFecha(detalle.fecha)} · {detalle.cajero} · {etiqueta(detalle.metodoPago)} · <Badge estado={detalle.estado} /></p>
          <table>
            <tbody>
              {detalle.detalles.map((d) => (
                <tr key={d.id}><td>{d.cantidad} × {d.nombreProducto}</td><td className="num">{fmtMoney(d.subtotal)}</td></tr>
              ))}
              <tr><td><strong>Total</strong></td><td className="num"><strong>{fmtMoney(detalle.total)}</strong></td></tr>
            </tbody>
          </table>
          {detalle.tipo === 'ENTREGA' && (
            <div className="caja-info">
              <div><strong>Entrega:</strong> <Badge estado={detalle.estadoEntrega} /></div>
              <div>Destino: {detalle.destino}</div>
              {detalle.contacto && <div>Contacto: {detalle.contacto} {detalle.telefono}</div>}
              {detalle.entregaIdExterna && <div>Id en Repartidores: {detalle.entregaIdExterna}</div>}
              {detalle.ultimoErrorIntegracion && <div className="texto-warn">Último error: {detalle.ultimoErrorIntegracion}</div>}
            </div>
          )}
          <div className="acciones">
            {detalle.estado === 'PAGADA' && detalle.estadoEntrega === 'PENDIENTE_ENVIO' && (
              <button className="btn btn-sec" onClick={() => accion(() => api.post(`/ventas/${detalle.id}/reintentar-entrega`))}>
                Reintentar envío a Repartidores
              </button>
            )}
            {esGerente && detalle.estado === 'PAGADA' && (
              <button
                className="btn btn-peligro"
                onClick={() => confirm('¿Cancelar la venta y regresar los insumos al inventario?') &&
                  accion(() => api.post(`/ventas/${detalle.id}/cancelar`))}
              >
                Cancelar venta
              </button>
            )}
          </div>
        </Modal>
      )}
    </div>
  )
}
