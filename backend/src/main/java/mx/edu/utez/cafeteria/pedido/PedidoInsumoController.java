package mx.edu.utez.cafeteria.pedido;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import mx.edu.utez.cafeteria.common.ApiException;
import mx.edu.utez.cafeteria.integracion.IntegracionService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Pedidos de insumos a la Tienda (solo GERENTE). */
@RestController
@RequestMapping("/pedidos-insumos")
public class PedidoInsumoController {
    private final PedidoInsumoService service;
    private final PedidoInsumoRepository repo;
    private final IntegracionService integracion;

    public PedidoInsumoController(PedidoInsumoService service, PedidoInsumoRepository repo,
                                  IntegracionService integracion) {
        this.service = service;
        this.repo = repo;
        this.integracion = integracion;
    }

    public record LineaRequest(@NotNull Long insumoId, @NotNull @Positive BigDecimal cantidad) {}

    public record PedidoRequest(@NotEmpty @Valid List<LineaRequest> lineas, @Size(max = 255) String notas) {}

    @GetMapping
    public List<PedidoInsumo> listar() {
        return repo.findTop100ByOrderByFechaDesc();
    }

    @GetMapping("/{id}")
    public PedidoInsumo obtener(@PathVariable Long id) {
        return repo.findById(id).orElseThrow(() -> ApiException.notFound("Pedido"));
    }

    /** Crea el pedido y lo manda a la Tienda. Si la Tienda no responde queda PENDIENTE_ENVIO. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoInsumo crear(@Valid @RequestBody PedidoRequest req, Authentication auth) {
        PedidoInsumo p = service.crear(
                req.lineas().stream().map(l -> new PedidoInsumoService.Linea(l.insumoId(), l.cantidad())).toList(),
                req.notas(), auth.getName());
        return integracion.enviarPedidoATienda(p.getId());
    }

    @PostMapping("/{id}/reintentar")
    public PedidoInsumo reintentar(@PathVariable Long id) {
        PedidoInsumo p = obtener(id);
        if (p.getEstado() != EstadoPedido.PENDIENTE_ENVIO) {
            throw ApiException.conflict("El pedido ya fue enviado a la Tienda");
        }
        return integracion.enviarPedidoATienda(id);
    }

    /**
     * Respaldo manual: si la integración falla el gerente confirma que llegó
     * y el stock se suma igual que con el webhook (una sola vez).
     */
    @PostMapping("/{id}/recibir")
    public PedidoInsumo recibir(@PathVariable Long id, Authentication auth) {
        if (!service.cambiarEstado(id, EstadoPedido.ENTREGADO, "MANUAL:" + auth.getName(), null)) {
            throw ApiException.conflict("El pedido ya estaba cerrado (" + obtener(id).getEstado() + ")");
        }
        return obtener(id);
    }

    /** Solo antes de que la Tienda lo acepte. */
    @PostMapping("/{id}/cancelar")
    public PedidoInsumo cancelar(@PathVariable Long id) {
        PedidoInsumo p = obtener(id);
        if (p.getEstado() != EstadoPedido.PENDIENTE_ENVIO && p.getEstado() != EstadoPedido.ENVIADO) {
            throw ApiException.conflict("Ya no se puede cancelar: el pedido está " + p.getEstado());
        }
        service.cambiarEstado(id, EstadoPedido.CANCELADO, "MANUAL", null);
        return obtener(id);
    }
}
