# Contratos de integración: pro-1 Cafetería

Este documento es para los equipos de **pro-2 Repartidores** y **pro-3 Tienda**. Dice qué JSON manda la Cafetería, qué espera de vuelta y qué recibe. Es una **propuesta**: si algo no les cuadra, lo ajustamos juntos antes de programarlo.

Reglas generales:

- Todas las llamadas entre sistemas van por la URL pública `https://davidreds.duckdns.org/pro-N-api/...`.
- Autenticación con el header `X-API-KEY`. Cada sistema **emite** su propia llave y se la da al que lo va a llamar.
- JSON en UTF-8. Las fechas van en ISO-8601 (`2026-12-08T18:30:00Z`).
- Los estados van en MAYÚSCULAS con guion bajo (`EN_CAMINO`).
- Toda llamada puede repetirse (por reintentos o por el Background Sync de la PWA). El receptor debe ser **idempotente**.

## Llaves (X-API-KEY)

| Quién llama | A quién | Llave que usa | Dónde la guarda la Cafetería |
|---|---|---|---|
| Cafetería | Tienda | la que emite la **Tienda** para la Cafetería | Jenkins: `pro1-tienda-api-key` |
| Cafetería | Repartidores | la que emite **Repartidores** para la Cafetería | Jenkins: `pro1-repartidores-api-key` |
| Tienda o Repartidores | Cafetería | la que emite la **Cafetería** (`pro1-inbound-api-key`) | Jenkins: `pro1-inbound-api-key` |

Para probar su llave contra la Cafetería:

```bash
curl -H "X-API-KEY: <llave>" https://davidreds.duckdns.org/pro-1-api/integraciones/ping
# {"ok":true,"sistema":"pro-1 cafeteria"}
```

## Referencias

La Cafetería identifica sus registros con una referencia de texto que **viaja en todas las llamadas**:

- `CAF-PEDIDO-{id}`: un pedido de insumos a la Tienda.
- `CAF-VENTA-{id}`: una venta con entrega de comida a una oficina.

Con esa referencia la Cafetería sabe a qué registro aplicar cada webhook.

---

## 1. Cafetería → Tienda: pedido de insumos

`POST https://davidreds.duckdns.org/pro-3-api/integraciones/pedidos`

```json
{
  "referenciaCliente": "CAF-PEDIDO-15",
  "cliente": "Cafetería UTEZ",
  "direccionEntrega": "Cafetería central, UTEZ",
  "callbackUrl": "https://davidreds.duckdns.org/pro-1-api/integraciones/pedidos",
  "callbackEntregasUrl": "https://davidreds.duckdns.org/pro-1-api/integraciones/entregas",
  "notas": "urgente",
  "productos": [
    { "sku": "CAFE-GRANO-1KG", "cantidad": 5 },
    { "sku": "LECHE-ENTERA-1L", "cantidad": 24 }
  ]
}
```

Respuesta esperada: `201` (o `200`).

```json
{ "pedidoId": "88", "estado": "RECIBIDO" }
```

- `pedidoId` es el folio de la Tienda. Mándenlo como **string** aunque sea numérico.
- **Idempotencia:** si llega otra vez la misma `referenciaCliente`, regresen el pedido que ya existe y no creen otro. Si la Tienda no respondió a tiempo, la Cafetería reintenta sola cada 2 minutos.
- Cualquier código distinto de 2xx, o no responder en 5 segundos, se toma como "no se envió" y se reintenta.

### Lo que la Tienda debe pasarle a Repartidores

Cuando la Tienda pida la entrega a Repartidores, debe mandar:

- `referenciaExterna` = la `referenciaCliente` de la Cafetería (`CAF-PEDIDO-15`).
- `callbackUrl` = `callbackEntregasUrl` que mandó la Cafetería.

Así, cuando el repartidor marque "entregado", Repartidores avisa **directamente** a la Cafetería y su inventario sube solo (paso 4 del diagrama). Si Repartidores acepta varias URLs de callback, la Tienda puede agregar también la suya.

## 2. Cafetería → Tienda: catálogo (lectura)

`GET https://davidreds.duckdns.org/pro-3-api/integraciones/catalogo`

```json
[
  { "sku": "CAFE-GRANO-1KG", "nombre": "Café en grano 1 kg", "unidad": "kg", "precio": 320.00, "existencias": 40 }
]
```

El gerente lo usa para capturar el SKU de cada insumo.

## 3. Tienda → Cafetería: cambio de estado de un pedido (webhook)

`POST https://davidreds.duckdns.org/pro-1-api/integraciones/pedidos` con `X-API-KEY: <llave de la Cafetería>`

```json
{
  "pedidoId": "88",
  "referenciaCliente": "CAF-PEDIDO-15",
  "estado": "ACEPTADO",
  "motivo": null,
  "entregaId": null
}
```

| `estado` | Qué significa para la Cafetería |
|---|---|
| `RECIBIDO` | Pedido registrado en la Tienda |
| `ACEPTADO` | La Tienda lo va a surtir |
| `EN_CAMINO` | Ya salió con Repartidores |
| `ENTREGADO` | Llegó: se suma el stock (solo si Repartidores no lo avisó antes) |
| `RECHAZADO` | No se surte; mandar `motivo` (ej. "sin existencias de LECHE-ENTERA-1L") |
| `CANCELADO` | Cancelado |

## 4. Cafetería → Repartidores: solicitar entrega de comida

`POST https://davidreds.duckdns.org/pro-2-api/integraciones/entregas`

```json
{
  "referenciaExterna": "CAF-VENTA-42",
  "cliente": "Cafetería UTEZ",
  "origen": "Cafetería central, UTEZ",
  "destino": "Edificio D, oficina 12",
  "contacto": "Mtra. López",
  "telefono": "7771234567",
  "notas": "Tocar en recepción",
  "productos": [
    { "descripcion": "Café con leche", "cantidad": 2 },
    { "descripcion": "Sándwich de jamón y queso", "cantidad": 1 }
  ],
  "callbackUrl": "https://davidreds.duckdns.org/pro-1-api/integraciones/entregas"
}
```

Respuesta esperada: `201` (o `200`).

```json
{ "entregaId": "120", "estado": "PENDIENTE" }
```

Aplica la misma idempotencia: la misma `referenciaExterna` no debe crear dos entregas.

## 5. Repartidores → Cafetería: cambio de estado de una entrega (webhook)

`POST {callbackUrl}`, es decir `https://davidreds.duckdns.org/pro-1-api/integraciones/entregas`, con `X-API-KEY: <llave de la Cafetería>`

```json
{
  "entregaId": "120",
  "referenciaExterna": "CAF-VENTA-42",
  "estado": "ENTREGADO",
  "fecha": "2026-12-08T18:30:00Z",
  "repartidor": "Juan P."
}
```

Estados que se aceptan: `PENDIENTE`, `ASIGNADA`, `EN_CAMINO`, `ENTREGADO`, `CANCELADA`. Un estado desconocido regresa `400`.

Respuesta de la Cafetería: `200`.

```json
{ "recibido": true, "aplicado": true, "detalle": "Pedido 15 -> ENTREGADO" }
```

- `aplicado: false` quiere decir que el aviso ya se había procesado o llegó atrasado. **No es un error.** Repartidores puede repetir el webhook sin problema: el stock se suma **una sola vez**.
- `401`: la llave es incorrecta.
- `404`: la referencia no existe en la Cafetería.
- `400`: el estado es inválido.
- Si la Cafetería no responde 2xx, Repartidores debería reintentar (por ejemplo a los 30 s, 2 min y 10 min).

Cuando la referencia es `CAF-PEDIDO-…` y el estado es `ENTREGADO`, el inventario de insumos de la Cafetería sube automáticamente.

---

## Resumen de endpoints de la Cafetería para otros sistemas

| Método | Ruta pública | Quién la llama |
|---|---|---|
| GET | `/pro-1-api/integraciones/ping` | cualquiera, para probar su llave |
| POST | `/pro-1-api/integraciones/entregas` | Repartidores (webhook) |
| POST | `/pro-1-api/integraciones/pedidos` | Tienda (webhook) |
