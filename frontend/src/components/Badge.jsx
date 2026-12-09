import { etiqueta } from '../utils'

const TONO = {
  ENTREGADO: 'ok', PAGADA: 'ok', ACEPTADO: 'info', EN_CAMINO: 'info', ASIGNADA: 'info',
  SOLICITADA: 'info', ENVIADO: 'info', PENDIENTE_ENVIO: 'warn', RECHAZADO: 'bad',
  CANCELADA: 'muted', CANCELADO: 'muted', BAJO: 'bad',
}

export default function Badge({ estado, children }) {
  return <span className={`badge badge-${TONO[estado] ?? 'muted'}`}>{children ?? etiqueta(estado)}</span>
}
