package mx.edu.utez.cafeteria.venta;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mx.edu.utez.cafeteria.common.ApiException;
import mx.edu.utez.cafeteria.insumo.InventarioService;
import mx.edu.utez.cafeteria.insumo.TipoMovimiento;
import mx.edu.utez.cafeteria.producto.Producto;
import mx.edu.utez.cafeteria.producto.ProductoRepository;
import mx.edu.utez.cafeteria.producto.RecetaItem;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VentaService {
    private final VentaRepository ventas;
    private final ProductoRepository productos;
    private final InventarioService inventario;

    public VentaService(VentaRepository ventas, ProductoRepository productos, InventarioService inventario) {
        this.ventas = ventas;
        this.productos = productos;
        this.inventario = inventario;
    }

    public record Linea(Long productoId, int cantidad) {}

    public record NuevaVenta(TipoVenta tipo, MetodoPago metodoPago, List<Linea> lineas,
                             String destino, String contacto, String telefono, String notas) {}

    /**
     * Registra la venta y descuenta los insumos según la receta de cada producto.
     * Si es ENTREGA queda en PENDIENTE_ENVIO; la solicitud a Repartidores se hace
     * fuera de esta transacción (ver IntegracionService), así la venta nunca se
     * pierde aunque Repartidores esté caído.
     */
    @Transactional
    public Venta registrar(NuevaVenta req, String cajero) {
        if (req.lineas() == null || req.lineas().isEmpty()) {
            throw ApiException.badRequest("La venta no tiene productos");
        }
        if (req.tipo() == TipoVenta.ENTREGA && (req.destino() == null || req.destino().isBlank())) {
            throw ApiException.badRequest("Para una entrega indica el edificio/oficina de destino");
        }

        // Agrupar por producto por si el mismo viene en dos líneas
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (Linea l : req.lineas()) {
            if (l.productoId() == null || l.cantidad() <= 0) {
                throw ApiException.badRequest("Cada producto necesita una cantidad mayor a cero");
            }
            cantidades.merge(l.productoId(), l.cantidad(), Integer::sum);
        }

        Venta v = new Venta();
        v.setCajero(cajero);
        v.setTipo(req.tipo());
        v.setMetodoPago(req.metodoPago());
        if (req.tipo() == TipoVenta.ENTREGA) {
            v.setDestino(req.destino().trim());
            v.setContacto(trim(req.contacto()));
            v.setTelefono(trim(req.telefono()));
            v.setNotas(trim(req.notas()));
            v.setEstadoEntrega(EstadoEntrega.PENDIENTE_ENVIO);
        }

        BigDecimal total = BigDecimal.ZERO;
        for (var e : cantidades.entrySet()) {
            Producto p = productos.findById(e.getKey()).orElseThrow(() -> ApiException.notFound("Producto"));
            if (!p.isActivo()) {
                throw ApiException.badRequest(p.getNombre() + " no está disponible");
            }
            VentaDetalle d = new VentaDetalle(v, p.getId(), p.getNombre(), e.getValue(), p.getPrecio());
            v.getDetalles().add(d);
            total = total.add(d.getSubtotal());
        }
        v.setTotal(total);
        v = ventas.save(v);

        // Descontar insumos (lanza 409 si no alcanza el stock y se revierte todo)
        for (var e : cantidades.entrySet()) {
            Producto p = productos.findById(e.getKey()).orElseThrow();
            for (RecetaItem r : p.getReceta()) {
                BigDecimal consumo = r.getCantidad().multiply(BigDecimal.valueOf(e.getValue())).negate();
                inventario.mover(r.getInsumo().getId(), TipoMovimiento.SALIDA_VENTA, consumo,
                        "VENTA-" + v.getId(), cajero, false);
            }
        }
        return v;
    }

    /** Cancela una venta y regresa los insumos al inventario. */
    @Transactional
    public Venta cancelar(Long id, String usuario) {
        Venta v = ventas.findByIdForUpdate(id).orElseThrow(() -> ApiException.notFound("Venta"));
        if (v.getEstado() == EstadoVenta.CANCELADA) {
            throw ApiException.conflict("La venta ya estaba cancelada");
        }
        if (v.getTipo() == TipoVenta.ENTREGA && v.getEstadoEntrega() != EstadoEntrega.PENDIENTE_ENVIO
                && v.getEstadoEntrega() != EstadoEntrega.CANCELADA) {
            throw ApiException.conflict("La entrega ya está en manos de Repartidores ("
                    + v.getEstadoEntrega() + "); no se puede cancelar desde aquí");
        }
        v.setEstado(EstadoVenta.CANCELADA);
        if (v.getTipo() == TipoVenta.ENTREGA) {
            v.setEstadoEntrega(EstadoEntrega.CANCELADA);
        }
        for (VentaDetalle d : v.getDetalles()) {
            productos.findById(d.getProductoId()).ifPresent(p -> {
                for (RecetaItem r : p.getReceta()) {
                    BigDecimal regreso = r.getCantidad().multiply(BigDecimal.valueOf(d.getCantidad()));
                    inventario.mover(r.getInsumo().getId(), TipoMovimiento.AJUSTE, regreso,
                            "Cancelación VENTA-" + v.getId(), usuario, true);
                }
            });
        }
        return v;
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
