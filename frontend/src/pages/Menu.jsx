import { useEffect, useState } from 'react'
import { api } from '../api/client'
import Aviso from '../components/Aviso'
import Badge from '../components/Badge'
import Modal from '../components/Modal'
import { useAuth } from '../context/AuthContext'
import { confirmarEliminar, fmtMoney, fmtNum } from '../utils'

const NUEVO = { nombre: '', descripcion: '', categoria: '', precio: '', activo: true, receta: [] }

export default function Menu() {
  const [productos, setProductos] = useState([])
  const [insumos, setInsumos] = useState([])
  const [editando, setEditando] = useState(null)
  const [error, setError] = useState('')
  const { esSuperadmin } = useAuth()

  const cargar = () => api.get('/productos').then(setProductos).catch((e) => setError(e.message))
  useEffect(() => {
    cargar()
    api.get('/insumos').then(setInsumos).catch(() => {})
  }, [])

  const abrir = (p) =>
    setEditando(
      p
        ? {
            ...p,
            descripcion: p.descripcion ?? '',
            receta: p.receta.map((r) => ({ insumoId: r.insumo.id, cantidad: r.cantidad })),
          }
        : NUEVO,
    )

  return (
    <div>
      <header className="pagina-cabecera">
        <h1>Menú</h1>
        <button className="btn btn-pri" onClick={() => abrir(null)}>+ Nuevo producto</button>
      </header>
      <Aviso onClose={() => setError('')}>{error}</Aviso>
      <div className="tarjeta tabla-envoltura">
        <table>
          <thead><tr><th>Producto</th><th>Categoría</th><th>Receta (por unidad)</th><th className="num">Precio</th><th>Estado</th><th></th></tr></thead>
          <tbody>
            {productos.map((p) => (
              <tr key={p.id}>
                <td><strong>{p.nombre}</strong>{p.descripcion && <div className="tenue">{p.descripcion}</div>}</td>
                <td>{p.categoria}</td>
                <td className="tenue">
                  {p.receta.length ? p.receta.map((r) => `${fmtNum(r.cantidad)} ${r.insumo.unidad} ${r.insumo.nombre}`).join(' · ') : 'Sin receta'}
                </td>
                <td className="num">{fmtMoney(p.precio)}</td>
                <td>{p.activo ? <Badge estado="PAGADA">Activo</Badge> : <Badge estado="CANCELADA">Oculto</Badge>}</td>
                <td className="acciones-fila">
                  <button className="btn btn-sec btn-chico" onClick={() => abrir(p)}>Editar</button>
                  {esSuperadmin && (
                    <button
                      className="btn btn-peligro btn-chico"
                      onClick={async () => { if (await confirmarEliminar(api, `/productos/${p.id}`, p.nombre, setError)) cargar() }}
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
      {editando && (
        <FormProducto
          inicial={editando}
          insumos={insumos}
          categorias={[...new Set(productos.map((p) => p.categoria))]}
          onClose={() => setEditando(null)}
          onGuardado={() => { setEditando(null); cargar() }}
        />
      )}
    </div>
  )
}

function FormProducto({ inicial, insumos, categorias, onClose, onGuardado }) {
  const [f, setF] = useState(inicial)
  const [error, setError] = useState('')
  const [guardando, setGuardando] = useState(false)

  const setReceta = (i, campo, valor) =>
    setF({ ...f, receta: f.receta.map((r, j) => (j === i ? { ...r, [campo]: valor } : r)) })

  const guardar = async (e) => {
    e.preventDefault()
    setError('')
    setGuardando(true)
    const body = {
      ...f,
      precio: Number(f.precio),
      receta: f.receta.filter((r) => r.insumoId).map((r) => ({ insumoId: Number(r.insumoId), cantidad: Number(r.cantidad) })),
    }
    try {
      if (f.id) await api.put(`/productos/${f.id}`, body)
      else await api.post('/productos', body)
      onGuardado()
    } catch (err) {
      setError(err.message)
    } finally {
      setGuardando(false)
    }
  }

  return (
    <Modal titulo={f.id ? 'Editar producto' : 'Nuevo producto'} onClose={onClose} ancho={620}>
      <form onSubmit={guardar} className="form">
        <Aviso>{error}</Aviso>
        <div className="fila-2">
          <label>Nombre *<input value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} required /></label>
          <label>Categoría *
            <input list="categorias" value={f.categoria} onChange={(e) => setF({ ...f, categoria: e.target.value })} required />
            <datalist id="categorias">{categorias.map((c) => <option key={c} value={c} />)}</datalist>
          </label>
        </div>
        <label>Descripción<input value={f.descripcion} onChange={(e) => setF({ ...f, descripcion: e.target.value })} /></label>
        <div className="fila-2">
          <label>Precio *<input type="number" min="0.01" step="0.01" value={f.precio} onChange={(e) => setF({ ...f, precio: e.target.value })} required /></label>
          <label className="check"><input type="checkbox" checked={f.activo} onChange={(e) => setF({ ...f, activo: e.target.checked })} /> Visible en punto de venta</label>
        </div>

        <h3>Receta <small className="tenue">insumos que se descuentan por cada unidad vendida</small></h3>
        {f.receta.map((r, i) => {
          const ins = insumos.find((x) => x.id === Number(r.insumoId))
          return (
            <div key={i} className="fila-receta">
              <select value={r.insumoId} onChange={(e) => setReceta(i, 'insumoId', e.target.value)} required>
                <option value="">Insumo…</option>
                {insumos.map((x) => <option key={x.id} value={x.id}>{x.nombre}</option>)}
              </select>
              <input type="number" min="0.001" step="0.001" value={r.cantidad} onChange={(e) => setReceta(i, 'cantidad', e.target.value)} required />
              <span className="tenue">{ins?.unidad}</span>
              <button type="button" className="btn-icono" onClick={() => setF({ ...f, receta: f.receta.filter((_, j) => j !== i) })} aria-label="Quitar">×</button>
            </div>
          )
        })}
        <button type="button" className="btn btn-sec btn-chico" onClick={() => setF({ ...f, receta: [...f.receta, { insumoId: '', cantidad: '' }] })}>
          + Agregar insumo
        </button>

        <div className="acciones">
          <button type="button" className="btn btn-sec" onClick={onClose}>Cancelar</button>
          <button className="btn btn-pri" disabled={guardando}>{guardando ? 'Guardando…' : 'Guardar'}</button>
        </div>
      </form>
    </Modal>
  )
}
