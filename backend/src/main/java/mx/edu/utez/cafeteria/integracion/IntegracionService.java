package mx.edu.utez.cafeteria.integracion;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import mx.edu.utez.cafeteria.common.ApiException;
import mx.edu.utez.cafeteria.config.CafeteriaProperties;
import mx.edu.utez.cafeteria.integracion.Contratos.*;
import mx.edu.utez.cafeteria.pedido.EstadoPedido;
import mx.edu.utez.cafeteria.pedido.PedidoInsumo;
import mx.edu.utez.cafeteria.pedido.PedidoInsumoRepository;
import mx.edu.utez.cafeteria.pedido.PedidoInsumoService;
import mx.edu.utez.cafeteria.venta.EstadoEntrega;
import mx.edu.utez.cafeteria.venta.EstadoVenta;
import mx.edu.utez.cafeteria.venta.Venta;
import mx.edu.utez.cafeteria.venta.VentaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;

/**
 * Toda la comunicación con Tienda (pro-3) y Repartidores (pro-2).
 * Regla: la llamada HTTP se hace FUERA de una transacción de BD y un fallo nunca
 * rompe la operación local; el registro queda PENDIENTE_ENVIO y se reintenta.
 */
@Service
public class IntegracionService {
    private static final Logger log = LoggerFactory.getLogger(IntegracionService.class);
    private static final int MAX_INTENTOS = 30;

    private final ClientesExternos clientes;
    private final CafeteriaProperties.Integracion cfg;
    private final PedidoInsumoRepository pedidos;
    private final PedidoInsumoService pedidoService;
    private final VentaRepository ventas;
    private final TransactionTemplate tx;

    public IntegracionService(ClientesExternos clientes, CafeteriaProperties props, PedidoInsumoRepository pedidos,
                              PedidoInsumoService pedidoService, VentaRepository ventas, TransactionTemplate tx) {
        this.clientes = clientes;
        this.cfg = props.integracion();
        this.pedidos = pedidos;
        this.pedidoService = pedidoService;
        this.ventas = ventas;
        this.tx = tx;
    }

    // ===================== Salientes =====================

    /** synchronized: evita que el reintento automático y uno manual manden el mismo pedido a la vez. */
    public synchronized PedidoInsumo enviarPedidoATienda(Long pedidoId) {
        PedidoInsumo p = pedidos.findById(pedidoId).orElseThrow(() -> ApiException.notFound("Pedido"));
        if (p.getEstado() != EstadoPedido.PENDIENTE_ENVIO) {
            return p;
        }
        String error;
        if (!clientes.tiendaConfigurada()) {
            error = "Integración con Tienda sin configurar (TIENDA_BASE_URL / TIENDA_API_KEY)";
        } else {
            var req = new PedidoTiendaRequest(
                    p.referenciaExterna(), cfg.cafeteria().nombre(), cfg.cafeteria().direccion(),
                    cfg.callbackPedidos(), cfg.callbackEntregas(), p.getNotas(),
                    p.getDetalles().stream()
                            .map(d -> new PedidoTiendaRequest.Item(d.getSku(), d.getCantidad())).toList());
            try {
                PedidoTiendaResponse res = clientes.crearPedidoTienda(req);
                return tx.execute(s -> {
                    PedidoInsumo x = pedidos.findById(pedidoId).orElseThrow();
                    x.setFolioTienda(res == null ? null : res.pedidoId());
                    x.setIntentosEnvio(x.getIntentosEnvio() + 1);
                    x.setUltimoErrorIntegracion(null);
                    if (x.getEstado() == EstadoPedido.PENDIENTE_ENVIO) {
                        x.setEstado(EstadoPedido.ENVIADO);
                    }
                    log.info("Pedido {} enviado a Tienda, folio {}", pedidoId, x.getFolioTienda());
                    return x;
                });
            } catch (RestClientException e) {
                error = "Tienda no disponible: " + e.getMessage();
            }
        }
        final String err = error;
        log.warn("Pedido {}: {}", pedidoId, err);
        return tx.execute(s -> {
            PedidoInsumo x = pedidos.findById(pedidoId).orElseThrow();
            x.setIntentosEnvio(x.getIntentosEnvio() + 1);
            x.setUltimoErrorIntegracion(err);
            return x;
        });
    }

    public synchronized Venta solicitarEntregaVenta(Long ventaId) {
        Venta v = ventas.findById(ventaId).orElseThrow(() -> ApiException.notFound("Venta"));
        if (v.getEstadoEntrega() != EstadoEntrega.PENDIENTE_ENVIO || v.getEstado() != EstadoVenta.PAGADA) {
            return v;
        }
        String error;
        if (!clientes.repartidoresConfigurado()) {
            error = "Integración con Repartidores sin configurar (REPARTIDORES_BASE_URL / REPARTIDORES_API_KEY)";
        } else {
            var req = new EntregaRequest(
                    v.referenciaExterna(), cfg.cafeteria().nombre(), cfg.cafeteria().direccion(),
                    v.getDestino(), v.getContacto(), v.getTelefono(), v.getNotas(),
                    v.getDetalles().stream()
                            .map(d -> new EntregaRequest.Item(d.getNombreProducto(), BigDecimal.valueOf(d.getCantidad())))
                            .toList(),
                    cfg.callbackEntregas());
            try {
                EntregaResponse res = clientes.crearEntrega(req);
                return tx.execute(s -> {
                    Venta x = ventas.findById(ventaId).orElseThrow();
                    x.setEntregaIdExterna(res == null ? null : res.entregaId());
                    x.setIntentosEnvio(x.getIntentosEnvio() + 1);
                    x.setUltimoErrorIntegracion(null);
                    if (x.getEstadoEntrega() == EstadoEntrega.PENDIENTE_ENVIO) {
                        x.setEstadoEntrega(EstadoEntrega.SOLICITADA);
                    }
                    log.info("Venta {}: entrega registrada en Repartidores, id {}", ventaId, x.getEntregaIdExterna());
                    return x;
                });
            } catch (RestClientException e) {
                error = "Repartidores no disponible: " + e.getMessage();
            }
        }
        final String err = error;
        log.warn("Venta {}: {}", ventaId, err);
        return tx.execute(s -> {
            Venta x = ventas.findById(ventaId).orElseThrow();
            x.setIntentosEnvio(x.getIntentosEnvio() + 1);
            x.setUltimoErrorIntegracion(err);
            return x;
        });
    }

    public List<ProductoTienda> catalogoTienda() {
        if (!clientes.tiendaConfigurada()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Integración con Tienda sin configurar");
        }
        try {
            return clientes.catalogoTienda();
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "La Tienda no responde en este momento");
        }
    }

    /** Reintenta en segundo plano lo que quedó PENDIENTE_ENVIO porque el otro sistema estaba caído. */
    @Scheduled(initialDelay = 60_000, fixedDelayString = "${cafeteria.integracion.reintento-ms}")
    public void reintentarPendientes() {
        pedidos.findByEstadoAndIntentosEnvioLessThan(EstadoPedido.PENDIENTE_ENVIO, MAX_INTENTOS)
                .forEach(p -> enviarPedidoATienda(p.getId()));
        ventas.findByEstadoEntregaAndEstadoAndIntentosEnvioLessThan(EstadoEntrega.PENDIENTE_ENVIO,
                EstadoVenta.PAGADA, MAX_INTENTOS).forEach(v -> solicitarEntregaVenta(v.getId()));
    }

    // ===================== Entrantes (webhooks) =====================

    public record Resultado(boolean aplicado, String detalle) {}

    /** Webhook de Repartidores: puede ser de una venta a oficina o de un pedido de insumos. */
    public Resultado webhookEntrega(WebhookEntrega w) {
        String estado = norm(w.estado());
        String ref = w.referenciaExterna() == null ? "" : w.referenciaExterna().trim();

        Long pedidoId = idDe(ref, "CAF-PEDIDO-");
        if (pedidoId == null && w.entregaId() != null) {
            pedidoId = pedidos.findByEntregaIdExterna(w.entregaId()).map(PedidoInsumo::getId).orElse(null);
        }
        if (pedidoId != null) {
            final Long id = pedidoId;
            if (!pedidos.existsById(id)) {
                throw ApiException.notFound("Pedido " + ref);
            }
            EstadoPedido nuevo = switch (estado) {
                case "EN_CAMINO", "RECOGIDA" -> EstadoPedido.EN_CAMINO;
                case "ENTREGADO", "ENTREGADA" -> EstadoPedido.ENTREGADO;
                case "PENDIENTE", "ASIGNADA", "CANCELADA" -> null; // la Tienda decide si reasigna
                default -> throw ApiException.badRequest("Estado de entrega desconocido: " + w.estado());
            };
            tx.executeWithoutResult(s -> pedidos.findById(id).ifPresent(p -> p.setEstadoLogistica(estado)));
            if (nuevo == null) {
                return new Resultado(false, "Pedido " + id + ": estado logístico " + estado + " registrado");
            }
            boolean ok = pedidoService.cambiarEstado(id, nuevo, "WEBHOOK_REPARTIDORES", w.entregaId());
            return new Resultado(ok, "Pedido " + id + (ok ? " -> " + nuevo : ": sin cambios (ya estaba " + nuevo + " o cerrado)"));
        }

        Long ventaId = idDe(ref, "CAF-VENTA-");
        if (ventaId == null && w.entregaId() != null) {
            ventaId = ventas.findByEntregaIdExterna(w.entregaId()).map(Venta::getId).orElse(null);
        }
        if (ventaId == null) {
            throw ApiException.notFound("Referencia '" + ref + "'");
        }
        EstadoEntrega nuevo = switch (estado) {
            case "PENDIENTE", "SOLICITADA" -> EstadoEntrega.SOLICITADA;
            case "ASIGNADA" -> EstadoEntrega.ASIGNADA;
            case "EN_CAMINO", "RECOGIDA" -> EstadoEntrega.EN_CAMINO;
            case "ENTREGADO", "ENTREGADA" -> EstadoEntrega.ENTREGADO;
            case "CANCELADA", "CANCELADO" -> EstadoEntrega.CANCELADA;
            default -> throw ApiException.badRequest("Estado de entrega desconocido: " + w.estado());
        };
        final Long id = ventaId;
        Boolean ok = tx.execute(s -> {
            Venta v = ventas.findByIdForUpdate(id).orElseThrow(() -> ApiException.notFound("Venta " + ref));
            if (w.entregaId() != null && v.getEntregaIdExterna() == null) {
                v.setEntregaIdExterna(w.entregaId());
            }
            if (v.getEstadoEntrega() == null || !v.getEstadoEntrega().puedePasarA(nuevo)) {
                return false;
            }
            v.setEstadoEntrega(nuevo);
            return true;
        });
        return new Resultado(Boolean.TRUE.equals(ok), "Venta " + id + (Boolean.TRUE.equals(ok) ? " -> " + nuevo : ": sin cambios"));
    }

    /** Webhook de la Tienda sobre un pedido de insumos. */
    public Resultado webhookPedido(WebhookPedido w) {
        String ref = w.referenciaCliente() == null ? "" : w.referenciaCliente().trim();
        Long id = idDe(ref, "CAF-PEDIDO-");
        if (id == null && w.pedidoId() != null) {
            id = pedidos.findByFolioTienda(w.pedidoId()).map(PedidoInsumo::getId).orElse(null);
        }
        if (id == null || !pedidos.existsById(id)) {
            throw ApiException.notFound("Pedido '" + ref + "'");
        }
        EstadoPedido nuevo = switch (norm(w.estado())) {
            case "RECIBIDO", "ENVIADO" -> EstadoPedido.ENVIADO;
            case "ACEPTADO", "SURTIENDO", "EN_PREPARACION" -> EstadoPedido.ACEPTADO;
            case "EN_CAMINO", "EN_ENTREGA" -> EstadoPedido.EN_CAMINO;
            case "ENTREGADO" -> EstadoPedido.ENTREGADO;
            case "RECHAZADO" -> EstadoPedido.RECHAZADO;
            case "CANCELADO" -> EstadoPedido.CANCELADO;
            default -> throw ApiException.badRequest("Estado de pedido desconocido: " + w.estado());
        };
        final Long pid = id;
        tx.executeWithoutResult(s -> pedidos.findById(pid).ifPresent(p -> {
            if (w.pedidoId() != null && p.getFolioTienda() == null) {
                p.setFolioTienda(w.pedidoId());
            }
            if (w.motivo() != null && !w.motivo().isBlank()) {
                p.setUltimoErrorIntegracion("Tienda: " + w.motivo());
            }
        }));
        boolean ok = pedidoService.cambiarEstado(pid, nuevo, "WEBHOOK_TIENDA", w.entregaId());
        return new Resultado(ok, "Pedido " + pid + (ok ? " -> " + nuevo : ": sin cambios"));
    }

    private static String norm(String s) {
        if (s == null || s.isBlank()) {
            throw ApiException.badRequest("Falta el campo estado");
        }
        return s.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
    }

    private static Long idDe(String ref, String prefijo) {
        if (ref.startsWith(prefijo)) {
            try {
                return Long.parseLong(ref.substring(prefijo.length()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
