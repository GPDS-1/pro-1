const money = new Intl.NumberFormat('es-MX', { style: 'currency', currency: 'MXN' })
export const fmtMoney = (n) => money.format(Number(n ?? 0))

export const fmtNum = (n) =>
  Number(n ?? 0).toLocaleString('es-MX', { maximumFractionDigits: 3 })

export const fmtFecha = (iso) =>
  iso
    ? new Date(iso).toLocaleString('es-MX', {
        dateStyle: 'short',
        timeStyle: 'short',
        timeZone: 'America/Mexico_City',
      })
    : '—'

/** Fecha local YYYY-MM-DD (para inputs type=date). */
export const hoyISO = (offsetDias = 0) => {
  const d = new Date()
  d.setDate(d.getDate() + offsetDias)
  return d.toLocaleDateString('en-CA', { timeZone: 'America/Mexico_City' })
}

// Etiquetas legibles para estados
export const ETIQUETAS = {
  PENDIENTE_ENVIO: 'Pendiente de envío',
  SOLICITADA: 'Solicitada',
  ASIGNADA: 'Asignada',
  EN_CAMINO: 'En camino',
  ENTREGADO: 'Entregado',
  CANCELADA: 'Cancelada',
  CANCELADO: 'Cancelado',
  ENVIADO: 'Enviado a Tienda',
  ACEPTADO: 'Aceptado',
  RECHAZADO: 'Rechazado',
  PAGADA: 'Pagada',
  MOSTRADOR: 'Mostrador',
  ENTREGA: 'Entrega',
  EFECTIVO: 'Efectivo',
  TARJETA: 'Tarjeta',
  TRANSFERENCIA: 'Transferencia',
  GERENTE: 'Gerente',
  CAJERO: 'Cajero',
  SUPERADMIN: 'Superadmin',
}
export const etiqueta = (k) => ETIQUETAS[k] ?? k

/** Pide confirmación y elimina. Devuelve true si se eliminó. */
export async function confirmarEliminar(api, ruta, nombre, setError) {
  if (!window.confirm(`¿Eliminar "${nombre}"? Esta acción no se puede deshacer.`)) return false
  try {
    await api.del(ruta)
    return true
  } catch (e) {
    setError(e.message)
    return false
  }
}
