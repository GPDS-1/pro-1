package mx.edu.utez.cafeteria.integracion;

import java.math.BigDecimal;
import java.util.List;

/**
 * JSON que se intercambia con los otros sistemas. Ver docs/contratos-integracion.md.
 * Los nombres de campo son el contrato: no cambiarlos sin avisar a pro-2 y pro-3.
 */
public final class Contratos {
    private Contratos() {}

    // ---------- Cafetería -> Tienda (pro-3): POST /pro-3-api/integraciones/pedidos ----------
    public record PedidoTiendaRequest(
            String referenciaCliente,   // "CAF-PEDIDO-15": idempotencia, la Tienda no debe duplicar
            String cliente,             // "Cafetería UTEZ"
            String direccionEntrega,
            String callbackUrl,         // donde la Tienda nos avisa cambios del pedido
            String callbackEntregasUrl, // la Tienda lo pasa a Repartidores como callbackUrl
            String notas,
            List<Item> productos) {
        public record Item(String sku, BigDecimal cantidad) {}
    }

    public record PedidoTiendaResponse(String pedidoId, String estado) {}

    // ---------- Cafetería -> Repartidores (pro-2): POST /pro-2-api/integraciones/entregas ----------
    public record EntregaRequest(
            String referenciaExterna,   // "CAF-VENTA-42"
            String cliente,
            String origen,
            String destino,
            String contacto,
            String telefono,
            String notas,
            List<Item> productos,
            String callbackUrl) {
        public record Item(String descripcion, BigDecimal cantidad) {}
    }

    public record EntregaResponse(String entregaId, String estado) {}

    // ---------- Repartidores -> Cafetería: POST /pro-1-api/integraciones/entregas ----------
    public record WebhookEntrega(
            String entregaId,
            String referenciaExterna,
            String estado,              // PENDIENTE | ASIGNADA | EN_CAMINO | ENTREGADO | CANCELADA
            String fecha,
            String repartidor) {}

    // ---------- Tienda -> Cafetería: POST /pro-1-api/integraciones/pedidos ----------
    public record WebhookPedido(
            String pedidoId,
            String referenciaCliente,
            String estado,              // ACEPTADO | RECHAZADO | EN_CAMINO | ENTREGADO | CANCELADO
            String motivo,
            String entregaId) {}

    // ---------- Tienda -> Cafetería (lectura): GET /pro-3-api/integraciones/catalogo ----------
    public record ProductoTienda(String sku, String nombre, String unidad, BigDecimal precio, BigDecimal existencias) {}
}
