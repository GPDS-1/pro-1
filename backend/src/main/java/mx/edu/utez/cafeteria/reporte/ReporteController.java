package mx.edu.utez.cafeteria.reporte;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import mx.edu.utez.cafeteria.insumo.InsumoRepository;
import mx.edu.utez.cafeteria.pedido.EstadoPedido;
import mx.edu.utez.cafeteria.pedido.PedidoInsumoRepository;
import mx.edu.utez.cafeteria.venta.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import static mx.edu.utez.cafeteria.venta.VentaController.ZONA;

/** Reportes para el gerente. El volumen de una cafetería permite agregar en memoria. */
@RestController
@RequestMapping("/reportes")
public class ReporteController {
    private final VentaRepository ventas;
    private final InsumoRepository insumos;
    private final PedidoInsumoRepository pedidos;

    public ReporteController(VentaRepository ventas, InsumoRepository insumos, PedidoInsumoRepository pedidos) {
        this.ventas = ventas;
        this.insumos = insumos;
        this.pedidos = pedidos;
    }

    public record PorDia(LocalDate fecha, long ventas, BigDecimal total) {}
    public record PorProducto(String producto, long cantidad, BigDecimal total) {}
    public record PorGrupo(String nombre, long ventas, BigDecimal total) {}

    public record Resumen(
            LocalDate desde, LocalDate hasta,
            long numeroVentas, BigDecimal totalVendido, BigDecimal ticketPromedio, long ventasCanceladas,
            List<PorDia> porDia, List<PorProducto> topProductos,
            List<PorGrupo> porTipo, List<PorGrupo> porMetodoPago, List<PorGrupo> porCajero,
            long insumosBajoStock, long pedidosEnCurso) {}

    /** GET /reportes/resumen?desde=2026-12-01&hasta=2026-12-08 (por defecto, últimos 7 días). */
    @GetMapping("/resumen")
    @Transactional(readOnly = true)
    public Resumen resumen(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        LocalDate h = hasta == null ? LocalDate.now(ZONA) : hasta;
        LocalDate d = desde == null ? h.minusDays(6) : desde;
        Instant ini = d.atStartOfDay(ZONA).toInstant();
        Instant fin = h.plusDays(1).atStartOfDay(ZONA).toInstant();

        List<Venta> todas = ventas.findByFechaBetweenOrderByFechaDesc(ini, fin);
        List<Venta> pagadas = todas.stream().filter(v -> v.getEstado() == EstadoVenta.PAGADA).toList();
        BigDecimal total = suma(pagadas);

        Map<LocalDate, List<Venta>> porFecha = pagadas.stream()
                .collect(Collectors.groupingBy(v -> v.getFecha().atZone(ZONA).toLocalDate()));
        List<PorDia> porDia = new ArrayList<>();
        for (LocalDate f = d; !f.isAfter(h); f = f.plusDays(1)) {
            List<Venta> l = porFecha.getOrDefault(f, List.of());
            porDia.add(new PorDia(f, l.size(), suma(l)));
        }

        Map<String, long[]> cant = new HashMap<>();
        Map<String, BigDecimal> tot = new HashMap<>();
        for (Venta v : pagadas) {
            for (VentaDetalle det : v.getDetalles()) {
                cant.computeIfAbsent(det.getNombreProducto(), k -> new long[1])[0] += det.getCantidad();
                tot.merge(det.getNombreProducto(), det.getSubtotal(), BigDecimal::add);
            }
        }
        List<PorProducto> top = cant.entrySet().stream()
                .map(e -> new PorProducto(e.getKey(), e.getValue()[0], tot.get(e.getKey())))
                .sorted(Comparator.comparingLong(PorProducto::cantidad).reversed())
                .limit(10).toList();

        return new Resumen(d, h, pagadas.size(), total,
                pagadas.isEmpty() ? BigDecimal.ZERO
                        : total.divide(BigDecimal.valueOf(pagadas.size()), 2, RoundingMode.HALF_UP),
                todas.size() - pagadas.size(),
                porDia, top,
                agrupar(pagadas, v -> v.getTipo().name()),
                agrupar(pagadas, v -> v.getMetodoPago().name()),
                agrupar(pagadas, Venta::getCajero),
                insumos.findBajoStock().size(),
                pedidos.countByEstadoIn(List.of(EstadoPedido.PENDIENTE_ENVIO, EstadoPedido.ENVIADO,
                        EstadoPedido.ACEPTADO, EstadoPedido.EN_CAMINO)));
    }

    private static BigDecimal suma(List<Venta> l) {
        return l.stream().map(Venta::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static List<PorGrupo> agrupar(List<Venta> l, java.util.function.Function<Venta, String> key) {
        return l.stream().collect(Collectors.groupingBy(key)).entrySet().stream()
                .map(e -> new PorGrupo(e.getKey(), e.getValue().size(), suma(e.getValue())))
                .sorted(Comparator.comparing(PorGrupo::total).reversed())
                .toList();
    }
}
