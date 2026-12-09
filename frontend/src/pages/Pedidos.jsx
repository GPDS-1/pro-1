import { useCallback, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api } from '../api/client'
import Aviso from '../components/Aviso'
import Badge from '../components/Badge'
import Modal from '../components/Modal'
import { fmtFecha, fmtNum } from '../utils'

export default function Pedidos() {
  const [pedidos, setPedidos] = useState([])
  const [insumos, setInsumos] = useState([])
  const [integ, setInteg] = useState(null)
  const [nuevo, setNuevo] = useState(null)
  const [detalle, setDetalle] = useState(null)
  const [error, setError] = useState('')
  const [params, setParams] = useSearchParams()

  const cargar = useCallback(() => {
    api.get('/pedidos-insumos').then(setPedidos).catch((e) => setError(e.message))
  }, [])

  useEffect(() => {
    cargar()
    api.get('/integraciones-estado').then(setInteg).catch(() => {})
    const t = setInterval(cargar, 15000) // el webhook de Repartidores cambia estados
    return () => clearInterval(t)
  }, [cargar])

  useEffect(() => {
    api.get('/insumos').then((lista) => {
      setInsumos(lista)
      if (params.get('nuevo') === 'bajo-stock') {
        // Sugerir: llevar cada insumo bajo al doble del mínimo
        const lineas = lista
          .filter((i) => i.activo && i.bajoStock && i.skuTienda)
          .map((i) => ({ insumoId: i.id, cantidad: Math.max(Number(i.stockMinimo) * 2 - Number(i.stockActual), 1).toFixed(3) }))
        setNuevo({ lineas, notas: '' })
        setParams({}, { replace: true })
      }
    })
  }, []) // eslint-disable-line react-hooks/exhaustive-deps

  const accion = async (fn) => {
    setError('')
    try {
      const p = await fn()
      setDetalle(p)
      cargar()
    } catch (e) {
      setError(e.message)
    }
  }

  return (
    <div>
      <header className="pagina-cabecera">
        <h1>Pedidos de insumos a la Tienda</h1>
        <button className="btn btn-pri" onClick={() => setNuevo({ lineas: [{ insumoId: '', cantidad: '' }], notas: '' })}>+ Nuevo pedido</button>
      </header>
      <Aviso onClose={() => setError('')}>{error}</Aviso>
      {integ && (!integ.tienda.configurada || !integ.repartidores.configurado) && (
        <Aviso tipo="warn">
          Integración incompleta: {!integ.tienda.configurada && 'Tienda sin API key. '}
          {!integ.repartidores.configurado && 'Repartidores sin API key. '}
          Los pedidos se guardan y se envían solos cuando quede configurada.
        </Aviso>
      )}

      <div className="tarjeta tabla-envoltura">
        <table>
          <thead><tr><th>#</th><th>Fecha</th><th>Insumos</th><th>Folio Tienda</th><th>Estado</th><th>Logística</th></tr></thead>
          <tbody>
            {pedidos.map((p) => (
              <tr key={p.id} className="clic" onClick={() => setDetalle(p)}>
                <td>{p.id}</td>
                <td>{fmtFecha(p.fecha)}</td>
                <td>{p.detalles.map((d) => `${fmtNum(d.cantidad)} ${d.insumo.unidad} ${d.insumo.nombre}`).join(' · ')}</td>
                <td>{p.folioTienda ?? '—'}</td>
                <td><Badge estado={p.estado} /></td>
                <td>{p.estadoLogistica ?? '—'}</td>
              </tr>
            ))}
            {pedidos.length === 0 && <tr><td colSpan="6" className="tenue">Aún no hay pedidos.</td></tr>}
          </tbody>
        </table>
      </div>

      {nuevo && (
        <FormPedido inicial={nuevo} insumos={insumos} onClose={() => setNuevo(null)}
          onCreado={(p) => { setNuevo(null); setDetalle(p); cargar() }} />
      )}

      {detalle && (
        <Modal titulo={`Pedido #${detalle.id}`} onClose={() => setDetalle(null)}>
          <p><Badge estado={detalle.estado} /> <span className="tenue">creado {fmtFecha(detalle.fecha)} por {detalle.creadoPor}</span></p>
          <table>
            <tbody>
              {detalle.detalles.map((d) => (
                <tr key={d.id}><td>{d.insumo.nombre}</td><td>{d.sku}</td><td className="num">{fmtNum(d.cantidad)} {d.insumo.unidad}</td></tr>
              ))}
            </tbody>
          </table>
          <div className="caja-info">
            <div>Referencia: <code>CAF-PEDIDO-{detalle.id}</code></div>
            <div>Folio en Tienda: {detalle.folioTienda ?? '—'}</div>
            <div>Entrega en Repartidores: {detalle.entregaIdExterna ?? '—'} {detalle.estadoLogistica && `(${detalle.estadoLogistica})`}</div>
            {detalle.fechaEntrega && <div>Recibido: {fmtFecha(detalle.fechaEntrega)} · {detalle.recibidoPor}</div>}
            {detalle.ultimoErrorIntegracion && <div className="texto-warn">{detalle.ultimoErrorIntegracion}</div>}
          </div>
          <div className="acciones">
            {detalle.estado === 'PENDIENTE_ENVIO' && (
              <button className="btn btn-sec" onClick={() => accion(() => api.post(`/pedidos-insumos/${detalle.id}/reintentar`))}>Reintentar envío</button>
            )}
            {['PENDIENTE_ENVIO', 'ENVIADO'].includes(detalle.estado) && (
              <button className="btn btn-peligro" onClick={() => confirm('¿Cancelar el pedido?') && accion(() => api.post(`/pedidos-insumos/${detalle.id}/cancelar`))}>Cancelar</button>
            )}
            {!['ENTREGADO', 'RECHAZADO', 'CANCELADO'].includes(detalle.estado) && (
              <button className="btn btn-pri"
                onClick={() => confirm('¿Confirmas que los insumos llegaron? Se sumarán al inventario.') && accion(() => api.post(`/pedidos-insumos/${detalle.id}/recibir`))}>
                Marcar como recibido
              </button>
            )}
          </div>
        </Modal>
      )}
    </div>
  )
}

function FormPedido({ inicial, insumos, onClose, onCreado }) {
  const [f, setF] = useState(inicial)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const conSku = insumos.filter((i) => i.activo && i.skuTienda)
  const setLinea = (i, campo, v) => setF({ ...f, lineas: f.lineas.map((l, j) => (j === i ? { ...l, [campo]: v } : l)) })

  const enviar = async (e) => {
    e.preventDefault()
    setError('')
    setEnviando(true)
    try {
      const p = await api.post('/pedidos-insumos', {
        notas: f.notas,
        lineas: f.lineas.filter((l) => l.insumoId).map((l) => ({ insumoId: Number(l.insumoId), cantidad: Number(l.cantidad) })),
      })
      onCreado(p)
    } catch (err) {
      setError(err.message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <Modal titulo="Nuevo pedido a la Tienda" onClose={onClose} ancho={600}>
      <form className="form" onSubmit={enviar}>
        <Aviso>{error}</Aviso>
        {f.lineas.map((l, i) => {
          const ins = insumos.find((x) => x.id === Number(l.insumoId))
          return (
            <div key={i} className="fila-receta">
              <select value={l.insumoId} onChange={(e) => setLinea(i, 'insumoId', e.target.value)} required>
                <option value="">Insumo…</option>
                {conSku.map((x) => <option key={x.id} value={x.id}>{x.nombre} (hay {fmtNum(x.stockActual)} {x.unidad})</option>)}
              </select>
              <input type="number" min="0.001" step="0.001" value={l.cantidad} onChange={(e) => setLinea(i, 'cantidad', e.target.value)} required />
              <span className="tenue">{ins?.unidad}</span>
              <button type="button" className="btn-icono" onClick={() => setF({ ...f, lineas: f.lineas.filter((_, j) => j !== i) })} aria-label="Quitar">×</button>
            </div>
          )
        })}
        <button type="button" className="btn btn-sec btn-chico" onClick={() => setF({ ...f, lineas: [...f.lineas, { insumoId: '', cantidad: '' }] })}>+ Agregar insumo</button>
        <label>Notas<input value={f.notas} onChange={(e) => setF({ ...f, notas: e.target.value })} /></label>
        <p className="tenue">Solo aparecen insumos con SKU de la Tienda. Al llegar el pedido, Repartidores avisa y el inventario sube solo.</p>
        <div className="acciones">
          <button type="button" className="btn btn-sec" onClick={onClose}>Cancelar</button>
          <button className="btn btn-pri" disabled={enviando || !f.lineas.length}>{enviando ? 'Enviando…' : 'Enviar pedido'}</button>
        </div>
      </form>
    </Modal>
  )
}
