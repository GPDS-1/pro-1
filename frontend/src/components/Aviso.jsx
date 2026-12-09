export default function Aviso({ tipo = 'error', children, onClose }) {
  if (!children) return null
  return (
    <div className={`aviso aviso-${tipo}`} role={tipo === 'error' ? 'alert' : 'status'}>
      <span>{children}</span>
      {onClose && <button className="btn-icono" onClick={onClose} aria-label="Cerrar">×</button>}
    </div>
  )
}
