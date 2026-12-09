import { useEffect, useState } from 'react'
import { api } from '../api/client'
import Aviso from '../components/Aviso'
import Badge from '../components/Badge'
import Modal from '../components/Modal'
import { etiqueta, fmtFecha } from '../utils'

export default function Usuarios() {
  const [usuarios, setUsuarios] = useState([])
  const [form, setForm] = useState(null)
  const [error, setError] = useState('')

  const cargar = () => api.get('/usuarios').then(setUsuarios).catch((e) => setError(e.message))
  useEffect(() => { cargar() }, [])

  return (
    <div>
      <header className="pagina-cabecera">
        <h1>Usuarios</h1>
        <button className="btn btn-pri" onClick={() => setForm({ username: '', nombre: '', password: '', rol: 'CAJERO', activo: true })}>+ Nuevo usuario</button>
      </header>
      <Aviso onClose={() => setError('')}>{error}</Aviso>
      <div className="tarjeta tabla-envoltura">
        <table>
          <thead><tr><th>Usuario</th><th>Nombre</th><th>Rol</th><th>Estado</th><th>Alta</th><th></th></tr></thead>
          <tbody>
            {usuarios.map((u) => (
              <tr key={u.id} className={u.activo ? '' : 'inactivo'}>
                <td><strong>{u.username}</strong></td>
                <td>{u.nombre}</td>
                <td>{etiqueta(u.rol)}</td>
                <td>{u.activo ? <Badge estado="PAGADA">Activo</Badge> : <Badge estado="CANCELADA">Inactivo</Badge>}</td>
                <td>{fmtFecha(u.creadoEn)}</td>
                <td><button className="btn btn-sec btn-chico" onClick={() => setForm({ ...u, password: '' })}>Editar</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {form && <FormUsuario inicial={form} onClose={() => setForm(null)} onGuardado={() => { setForm(null); cargar() }} />}
    </div>
  )
}

function FormUsuario({ inicial, onClose, onGuardado }) {
  const [f, setF] = useState(inicial)
  const [error, setError] = useState('')
  const guardar = async (e) => {
    e.preventDefault()
    try {
      if (f.id) await api.put(`/usuarios/${f.id}`, { nombre: f.nombre, rol: f.rol, activo: f.activo, password: f.password || null })
      else await api.post('/usuarios', f)
      onGuardado()
    } catch (err) {
      setError(err.message)
    }
  }
  return (
    <Modal titulo={f.id ? `Editar ${f.username}` : 'Nuevo usuario'} onClose={onClose}>
      <form className="form" onSubmit={guardar}>
        <Aviso>{error}</Aviso>
        {!f.id && <label>Usuario *<input value={f.username} onChange={(e) => setF({ ...f, username: e.target.value })} required minLength={3} /></label>}
        <label>Nombre *<input value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} required /></label>
        <label>Rol
          <select value={f.rol} onChange={(e) => setF({ ...f, rol: e.target.value })}>
            <option value="CAJERO">Cajero</option>
            <option value="GERENTE">Gerente</option>
          </select>
        </label>
        <label>{f.id ? 'Nueva contraseña (opcional)' : 'Contraseña *'}
          <input type="password" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} required={!f.id} minLength={6} autoComplete="new-password" />
        </label>
        {f.id && <label className="check"><input type="checkbox" checked={f.activo} onChange={(e) => setF({ ...f, activo: e.target.checked })} /> Activo</label>}
        <div className="acciones">
          <button type="button" className="btn btn-sec" onClick={onClose}>Cancelar</button>
          <button className="btn btn-pri">Guardar</button>
        </div>
      </form>
    </Modal>
  )
}
