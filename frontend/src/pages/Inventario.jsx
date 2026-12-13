import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api/client'
import Aviso from '../components/Aviso'
import Badge from '../components/Badge'
import Modal from '../components/Modal'
import { useAuth } from '../context/AuthContext'
import { confirmarEliminar, fmtFecha, fmtNum } from '../utils'

const TIPO_MOV = { ENTRADA_PEDIDO: 'Entrada (pedido)', SALIDA_VENTA: 'Salida (venta)', AJUSTE: 'Ajuste' }

export default function Inventario() {
  const [insumos, setInsumos] = useState([])
  const [movs, setMovs] = useState([])
  const [form, setForm] = useState(null)
  const [ajuste, setAjuste] = useState(null)
  const [soloBajo, setSoloBajo] = useState(false)
  const [error, setError] = useState('')
  const navigate = useNavigate()
  const { esSuperadmin } = useAuth()

  const cargar = () => {
    api.get('/insumos').then(setInsumos).catch((e) => setError(e.message))
    api.get('/insumos/movimientos').then(setMovs).catch(() => {})
  }
  useEffect(cargar, [])

  const bajos = insumos.filter((i) => i.activo && i.bajoStock)
  const visibles = soloBajo ? bajos : insumos

  return (
    <div>
      <header className="pagina-cabecera">
        <h1>Inventario de insumos</h1>
        <button className="btn btn-pri" onClick={() => setForm({ nombre: '', unidad: '', stockInicial: 0, stockMinimo: 0, skuTienda: '', activo: true })}>
          + Nuevo insumo
        </button>
      </header>
      <Aviso onClose={() => setError('')}>{error}</Aviso>

      {bajos.length > 0 && (
        <div className="aviso aviso-warn">
          <span><strong>{bajos.length}</strong> insumo(s) en o debajo del mínimo: {bajos.map((b) => b.nombre).join(', ')}.</span>
          <button className="btn btn-pri btn-chico" onClick={() => navigate('/pedidos?nuevo=bajo-stock')}>Pedir a la Tienda</button>
        </div>
      )}

      <section className="tarjeta">
        <label className="check"><input type="checkbox" checked={soloBajo} onChange={(e) => setSoloBajo(e.target.checked)} /> Solo bajo stock</label>
        <div className="tabla-envoltura">
          <table>
            <thead><tr><th>Insumo</th><th className="num">Stock</th><th className="num">Mínimo</th><th>SKU Tienda</th><th>Estado</th><th></th></tr></thead>
            <tbody>
              {visibles.map((i) => (
                <tr key={i.id} className={i.activo ? '' : 'inactivo'}>
                  <td><strong>{i.nombre}</strong></td>
                  <td className="num">{fmtNum(i.stockActual)} {i.unidad}</td>
                  <td className="num">{fmtNum(i.stockMinimo)} {i.unidad}</td>
                  <td>{i.skuTienda ?? <span className="texto-warn">sin SKU</span>}</td>
                  <td>{!i.activo ? <Badge estado="CANCELADA">Inactivo</Badge> : i.bajoStock ? <Badge estado="BAJO">Bajo stock</Badge> : <Badge estado="PAGADA">OK</Badge>}</td>
                  <td className="acciones-fila">
                    <button className="btn btn-sec btn-chico" onClick={() => setAjuste({ insumo: i, cantidad: '', motivo: '' })}>Ajustar</button>
                    <button className="btn btn-sec btn-chico" onClick={() => setForm({ ...i, skuTienda: i.skuTienda ?? '' })}>Editar</button>
                    {esSuperadmin && (
                      <button
                        className="btn btn-peligro btn-chico"
                        onClick={async () => { if (await confirmarEliminar(api, `/insumos/${i.id}`, i.nombre, setError)) cargar() }}
                      >
                        Eliminar
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <section className="tarjeta">
        <h2>Últimos movimientos</h2>
        <div className="tabla-envoltura alto-max">
          <table>
            <thead><tr><th>Fecha</th><th>Insumo</th><th>Tipo</th><th className="num">Cantidad</th><th className="num">Queda</th><th>Referencia</th><th>Usuario</th></tr></thead>
            <tbody>
              {movs.map((m) => (
                <tr key={m.id}>
                  <td>{fmtFecha(m.fecha)}</td>
                  <td>{m.insumo.nombre}</td>
                  <td>{TIPO_MOV[m.tipo] ?? m.tipo}</td>
                  <td className={`num ${Number(m.cantidad) < 0 ? 'texto-bad' : 'texto-ok'}`}>{Number(m.cantidad) > 0 ? '+' : ''}{fmtNum(m.cantidad)}</td>
                  <td className="num">{fmtNum(m.stockResultante)}</td>
                  <td>{m.referencia}</td>
                  <td>{m.usuario}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {form && <FormInsumo inicial={form} onClose={() => setForm(null)} onGuardado={() => { setForm(null); cargar() }} />}
      {ajuste && <FormAjuste inicial={ajuste} onClose={() => setAjuste(null)} onGuardado={() => { setAjuste(null); cargar() }} />}
    </div>
  )
}

function FormInsumo({ inicial, onClose, onGuardado }) {
  const [f, setF] = useState(inicial)
  const [error, setError] = useState('')
  const guardar = async (e) => {
    e.preventDefault()
    try {
      const body = { ...f, stockMinimo: Number(f.stockMinimo), stockInicial: Number(f.stockInicial ?? 0) }
      if (f.id) await api.put(`/insumos/${f.id}`, body)
      else await api.post('/insumos', body)
      onGuardado()
    } catch (err) {
      setError(err.message)
    }
  }
  return (
    <Modal titulo={f.id ? 'Editar insumo' : 'Nuevo insumo'} onClose={onClose}>
      <form className="form" onSubmit={guardar}>
        <Aviso>{error}</Aviso>
        <div className="fila-2">
          <label>Nombre *<input value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} required /></label>
          <label>Unidad *<input value={f.unidad} onChange={(e) => setF({ ...f, unidad: e.target.value })} placeholder="kg, L, pz" required /></label>
        </div>
        <div className="fila-2">
          {!f.id && <label>Stock inicial<input type="number" min="0" step="0.001" value={f.stockInicial} onChange={(e) => setF({ ...f, stockInicial: e.target.value })} /></label>}
          <label>Stock mínimo *<input type="number" min="0" step="0.001" value={f.stockMinimo} onChange={(e) => setF({ ...f, stockMinimo: e.target.value })} required /></label>
        </div>
        <label>SKU en la Tienda <small className="tenue">(necesario para pedirlo a pro-3)</small>
          <input value={f.skuTienda} onChange={(e) => setF({ ...f, skuTienda: e.target.value })} />
        </label>
        {f.id && <label className="check"><input type="checkbox" checked={f.activo} onChange={(e) => setF({ ...f, activo: e.target.checked })} /> Activo</label>}
        {f.id && <p className="tenue">El stock solo cambia con ajustes, ventas y pedidos recibidos (queda registro).</p>}
        <div className="acciones">
          <button type="button" className="btn btn-sec" onClick={onClose}>Cancelar</button>
          <button className="btn btn-pri">Guardar</button>
        </div>
      </form>
    </Modal>
  )
}

function FormAjuste({ inicial, onClose, onGuardado }) {
  const [f, setF] = useState(inicial)
  const [error, setError] = useState('')
  const guardar = async (e) => {
    e.preventDefault()
    try {
      await api.post(`/insumos/${f.insumo.id}/ajustes`, { cantidad: Number(f.cantidad), motivo: f.motivo })
      onGuardado()
    } catch (err) {
      setError(err.message)
    }
  }
  return (
    <Modal titulo={`Ajustar ${f.insumo.nombre}`} onClose={onClose}>
      <form className="form" onSubmit={guardar}>
        <Aviso>{error}</Aviso>
        <p>Stock actual: <strong>{fmtNum(f.insumo.stockActual)} {f.insumo.unidad}</strong></p>
        <label>Cantidad (+ suma, − resta) *
          <input type="number" step="0.001" value={f.cantidad} onChange={(e) => setF({ ...f, cantidad: e.target.value })} required />
        </label>
        <label>Motivo *<input value={f.motivo} onChange={(e) => setF({ ...f, motivo: e.target.value })} placeholder="Conteo físico, merma, caducado…" required /></label>
        <div className="acciones">
          <button type="button" className="btn btn-sec" onClick={onClose}>Cancelar</button>
          <button className="btn btn-pri">Aplicar ajuste</button>
        </div>
      </form>
    </Modal>
  )
}
