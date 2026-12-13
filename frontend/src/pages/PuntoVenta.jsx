import { useEffect, useMemo, useState } from 'react'
import { api } from '../api/client'
import Aviso from '../components/Aviso'
import { fmtMoney } from '../utils'

const VACIO_ENTREGA = { destino: '', contacto: '', telefono: '', notas: '' }

export default function PuntoVenta() {
  const [productos, setProductos] = useState([])
  const [categoria, setCategoria] = useState('Todas')
  const [busqueda, setBusqueda] = useState('')
  const [carrito, setCarrito] = useState({}) // productoId -> cantidad
  const [tipo, setTipo] = useState('MOSTRADOR')
  const [metodoPago, setMetodoPago] = useState('EFECTIVO')
  const [entrega, setEntrega] = useState(VACIO_ENTREGA)
  const [error, setError] = useState('')
  const [exito, setExito] = useState('')
  const [cobrando, setCobrando] = useState(false)

  useEffect(() => {
    api.get('/productos?soloActivos=true').then(setProductos).catch((e) => setError(e.message))
  }, [])

  const categorias = useMemo(() => ['Todas', ...new Set(productos.map((p) => p.categoria))], [productos])
  const visibles = productos.filter(
    (p) =>
      (categoria === 'Todas' || p.categoria === categoria) &&
      p.nombre.toLowerCase().includes(busqueda.toLowerCase()),
  )
  const lineas = Object.entries(carrito)
    .map(([id, cantidad]) => ({ producto: productos.find((p) => p.id === Number(id)), cantidad }))
    .filter((l) => l.producto)
  const total = lineas.reduce((s, l) => s + Number(l.producto.precio) * l.cantidad, 0)

  const cambiar = (id, delta) =>
    setCarrito((c) => {
      const n = (c[id] ?? 0) + delta
      const copia = { ...c }
      if (n <= 0) delete copia[id]
      else copia[id] = n
      return copia
    })

  const cobrar = async () => {
    setError('')
    setExito('')
    if (tipo === 'ENTREGA' && !entrega.destino.trim()) {
      setError('Indica el edificio u oficina de destino')
      return
    }
    setCobrando(true)
    try {
      const v = await api.post('/ventas', {
        tipo,
        metodoPago,
        lineas: lineas.map((l) => ({ productoId: l.producto.id, cantidad: l.cantidad })),
        ...(tipo === 'ENTREGA' ? entrega : {}),
      })
      let msg = `Venta #${v.id} registrada · ${fmtMoney(v.total)}`
      if (v.tipo === 'ENTREGA') {
        msg +=
          v.estadoEntrega === 'PENDIENTE_ENVIO'
            ? ' · Repartidores no respondió: la entrega se enviará automáticamente en cuanto esté disponible.'
            : ' · Entrega solicitada a Repartidores.'
      }
      setExito(msg)
      setCarrito({})
      setEntrega(VACIO_ENTREGA)
    } catch (e) {
      setError(e.message)
    } finally {
      setCobrando(false)
    }
  }

  return (
    <div className="pos">
      <section className="pos-catalogo">
        <header className="pagina-cabecera">
          <h1>Punto de venta v1</h1>
          <input className="buscar" placeholder="Buscar producto…" value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
        </header>
        <div className="chips">
          {categorias.map((c) => (
            <button key={c} className={`chip ${c === categoria ? 'chip-activo' : ''}`} onClick={() => setCategoria(c)}>
              {c}
            </button>
          ))}
        </div>
        <div className="grid-productos">
          {visibles.map((p) => (
            <button key={p.id} className="producto" onClick={() => cambiar(p.id, 1)}>
              <span className="producto-cat">{p.categoria}</span>
              <strong>{p.nombre}</strong>
              <span className="producto-precio">{fmtMoney(p.precio)}</span>
              {carrito[p.id] && <span className="producto-cant">{carrito[p.id]}</span>}
            </button>
          ))}
          {visibles.length === 0 && <p className="tenue">No hay productos{busqueda && ' con ese nombre'}.</p>}
        </div>
      </section>

      <aside className="pos-ticket">
        <h2>Orden actual</h2>
        <Aviso onClose={() => setError('')}>{error}</Aviso>
        <Aviso tipo="ok" onClose={() => setExito('')}>{exito}</Aviso>

        <div className="ticket-lineas">
          {lineas.length === 0 && <p className="tenue">Toca un producto para agregarlo.</p>}
          {lineas.map(({ producto, cantidad }) => (
            <div key={producto.id} className="ticket-linea">
              <div>
                <strong>{producto.nombre}</strong>
                <small>{fmtMoney(producto.precio)} c/u</small>
              </div>
              <div className="contador">
                <button onClick={() => cambiar(producto.id, -1)} aria-label="Quitar uno">−</button>
                <span>{cantidad}</span>
                <button onClick={() => cambiar(producto.id, 1)} aria-label="Agregar uno">+</button>
              </div>
              <span className="ticket-sub">{fmtMoney(Number(producto.precio) * cantidad)}</span>
            </div>
          ))}
        </div>

        <div className="segmentado">
          <button className={tipo === 'MOSTRADOR' ? 'sel' : ''} onClick={() => setTipo('MOSTRADOR')}>En mostrador</button>
          <button className={tipo === 'ENTREGA' ? 'sel' : ''} onClick={() => setTipo('ENTREGA')}>Entrega en campus</button>
        </div>

        {tipo === 'ENTREGA' && (
          <div className="form-entrega">
            <label>Edificio / oficina *
              <input value={entrega.destino} onChange={(e) => setEntrega({ ...entrega, destino: e.target.value })} placeholder="Ej. Edificio D, oficina 12" />
            </label>
            <div className="fila-2">
              <label>Contacto
                <input value={entrega.contacto} onChange={(e) => setEntrega({ ...entrega, contacto: e.target.value })} />
              </label>
              <label>Teléfono
                <input value={entrega.telefono} onChange={(e) => setEntrega({ ...entrega, telefono: e.target.value })} />
              </label>
            </div>
            <label>Notas
              <input value={entrega.notas} onChange={(e) => setEntrega({ ...entrega, notas: e.target.value })} />
            </label>
          </div>
        )}

        <label>Método de pago
          <select value={metodoPago} onChange={(e) => setMetodoPago(e.target.value)}>
            <option value="EFECTIVO">Efectivo</option>
            <option value="TARJETA">Tarjeta</option>
            <option value="TRANSFERENCIA">Transferencia</option>
          </select>
        </label>

        <div className="ticket-total">
          <span>Total</span>
          <strong>{fmtMoney(total)}</strong>
        </div>
        <button className="btn btn-pri btn-bloque btn-grande" disabled={!lineas.length || cobrando} onClick={cobrar}>
          {cobrando ? 'Registrando…' : 'Cobrar'}
        </button>
        {lineas.length > 0 && (
          <button className="btn btn-sec btn-bloque" onClick={() => setCarrito({})}>Vaciar orden</button>
        )}
      </aside>
    </div>
  )
}
