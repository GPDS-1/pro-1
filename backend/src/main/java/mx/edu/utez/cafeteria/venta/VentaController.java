package mx.edu.utez.cafeteria.venta;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import mx.edu.utez.cafeteria.common.ApiException;
import mx.edu.utez.cafeteria.integracion.IntegracionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Punto de venta. Cajero y gerente; el cajero solo ve sus propias ventas. */
@RestController
@RequestMapping("/ventas")
public class VentaController {
    public static final ZoneId ZONA = ZoneId.of("America/Mexico_City");

    private final VentaService service;
    private final VentaRepository repo;
    private final IntegracionService integracion;

    public VentaController(VentaService service, VentaRepository repo, IntegracionService integracion) {
        this.service = service;
        this.repo = repo;
        this.integracion = integracion;
    }

    public record LineaRequest(@NotNull Long productoId, @Min(1) @Max(500) int cantidad) {}

    public record VentaRequest(
            @NotNull TipoVenta tipo,
            @NotNull MetodoPago metodoPago,
            @NotEmpty @Valid List<LineaRequest> lineas,
            @Size(max = 200) String destino,
            @Size(max = 100) String contacto,
            @Size(max = 20) String telefono,
            @Size(max = 255) String notas) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Venta crear(@Valid @RequestBody VentaRequest req, Authentication auth) {
        var nueva = new VentaService.NuevaVenta(req.tipo(), req.metodoPago(),
                req.lineas().stream().map(l -> new VentaService.Linea(l.productoId(), l.cantidad())).toList(),
                req.destino(), req.contacto(), req.telefono(), req.notas());
        Venta v = service.registrar(nueva, auth.getName());
        if (v.getTipo() == TipoVenta.ENTREGA) {
            // Ya está guardada; si Repartidores falla queda PENDIENTE_ENVIO y se reintenta.
            return integracion.solicitarEntregaVenta(v.getId());
        }
        return v;
    }

    /** ?desde=2026-12-01&hasta=2026-12-08 (fechas locales, inclusive). Por defecto: hoy. */
    @GetMapping
    public List<Venta> listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            Authentication auth) {
        LocalDate hoy = LocalDate.now(ZONA);
        Instant ini = (desde == null ? hoy : desde).atStartOfDay(ZONA).toInstant();
        Instant fin = (hasta == null ? hoy : hasta).plusDays(1).atStartOfDay(ZONA).toInstant();
        boolean gerente = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_GERENTE"));
        return gerente ? repo.findByFechaBetweenOrderByFechaDesc(ini, fin)
                : repo.findByFechaBetweenAndCajeroOrderByFechaDesc(ini, fin, auth.getName());
    }

    /** Entregas a oficinas que aún no terminan (para el tablero del mostrador). */
    @GetMapping("/entregas-activas")
    public List<Venta> entregasActivas() {
        return repo.findByTipoAndEstadoAndEstadoEntregaInOrderByFechaDesc(TipoVenta.ENTREGA, EstadoVenta.PAGADA,
                List.of(EstadoEntrega.PENDIENTE_ENVIO, EstadoEntrega.SOLICITADA,
                        EstadoEntrega.ASIGNADA, EstadoEntrega.EN_CAMINO));
    }

    @GetMapping("/{id}")
    public Venta obtener(@PathVariable Long id, Authentication auth) {
        Venta v = repo.findById(id).orElseThrow(() -> ApiException.notFound("Venta"));
        boolean gerente = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_GERENTE"));
        if (!gerente && !v.getCajero().equals(auth.getName())) {
            throw ApiException.notFound("Venta");
        }
        return v;
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize("hasRole('GERENTE')")
    public Venta cancelar(@PathVariable Long id, Authentication auth) {
        return service.cancelar(id, auth.getName());
    }

    /** Reintenta registrar la entrega en Repartidores ahora mismo. */
    @PostMapping("/{id}/reintentar-entrega")
    public Venta reintentar(@PathVariable Long id) {
        Venta v = repo.findById(id).orElseThrow(() -> ApiException.notFound("Venta"));
        if (v.getEstadoEntrega() != EstadoEntrega.PENDIENTE_ENVIO || v.getEstado() != EstadoVenta.PAGADA) {
            throw ApiException.conflict("Esta venta no tiene una entrega pendiente de enviar");
        }
        return integracion.solicitarEntregaVenta(id);
    }
}
