package mx.edu.utez.cafeteria.pedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import mx.edu.utez.cafeteria.common.ApiException;
import mx.edu.utez.cafeteria.insumo.Insumo;
import mx.edu.utez.cafeteria.insumo.InsumoRepository;
import mx.edu.utez.cafeteria.insumo.InventarioService;
import mx.edu.utez.cafeteria.insumo.TipoMovimiento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PedidoInsumoService {
    private static final Logger log = LoggerFactory.getLogger(PedidoInsumoService.class);

    private final PedidoInsumoRepository pedidos;
    private final InsumoRepository insumos;
    private final InventarioService inventario;

    public PedidoInsumoService(PedidoInsumoRepository pedidos, InsumoRepository insumos, InventarioService inventario) {
        this.pedidos = pedidos;
        this.insumos = insumos;
        this.inventario = inventario;
    }

    public record Linea(Long insumoId, BigDecimal cantidad) {}

    @Transactional
    public PedidoInsumo crear(List<Linea> lineas, String notas, String usuario) {
        if (lineas == null || lineas.isEmpty()) {
            throw ApiException.badRequest("El pedido no tiene insumos");
        }
        PedidoInsumo p = new PedidoInsumo();
        p.setCreadoPor(usuario);
        p.setNotas(notas == null || notas.isBlank() ? null : notas.trim());
        Set<Long> vistos = new HashSet<>();
        for (Linea l : lineas) {
            if (!vistos.add(l.insumoId())) {
                throw ApiException.badRequest("Un insumo aparece dos veces en el pedido");
            }
            if (l.cantidad() == null || l.cantidad().signum() <= 0) {
                throw ApiException.badRequest("Las cantidades deben ser mayores a cero");
            }
            Insumo i = insumos.findById(l.insumoId()).orElseThrow(() -> ApiException.notFound("Insumo"));
            if (i.getSkuTienda() == null) {
                throw ApiException.badRequest(i.getNombre()
                        + " no tiene SKU de la Tienda; captúralo en Inventario antes de pedirlo");
            }
            p.getDetalles().add(new PedidoInsumoDetalle(p, i, l.cantidad()));
        }
        return pedidos.save(p);
    }

    /**
     * Cambia el estado de un pedido. Si pasa a ENTREGADO suma el stock UNA sola vez:
     * la fila se bloquea y un ENTREGADO repetido (reintento de webhook, Background Sync
     * de la PWA) ya no puede avanzar porque ENTREGADO es final.
     *
     * @return true si el estado cambió
     */
    @Transactional
    public boolean cambiarEstado(Long pedidoId, EstadoPedido nuevo, String origen, String entregaId) {
        PedidoInsumo p = pedidos.findByIdForUpdate(pedidoId).orElseThrow(() -> ApiException.notFound("Pedido"));
        if (entregaId != null && p.getEntregaIdExterna() == null) {
            p.setEntregaIdExterna(entregaId);
        }
        if (!p.getEstado().puedePasarA(nuevo)) {
            log.info("Pedido {}: se ignora {} -> {} (origen {})", p.getId(), p.getEstado(), nuevo, origen);
            return false;
        }
        p.setEstado(nuevo);
        if (nuevo == EstadoPedido.ENTREGADO) {
            p.setFechaEntrega(Instant.now());
            p.setRecibidoPor(origen);
            for (PedidoInsumoDetalle d : p.getDetalles()) {
                inventario.mover(d.getInsumo().getId(), TipoMovimiento.ENTRADA_PEDIDO, d.getCantidad(),
                        p.referenciaExterna(), origen, true);
            }
            log.info("Pedido {} entregado ({}): stock actualizado", p.getId(), origen);
        }
        return true;
    }
}
