package mx.edu.utez.cafeteria.insumo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import mx.edu.utez.cafeteria.common.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Inventario de insumos (solo GERENTE). */
@RestController
@RequestMapping("/insumos")
public class InsumoController {
    private final InsumoRepository repo;
    private final MovimientoRepository movimientos;
    private final InventarioService inventario;

    public InsumoController(InsumoRepository repo, MovimientoRepository movimientos, InventarioService inventario) {
        this.repo = repo;
        this.movimientos = movimientos;
        this.inventario = inventario;
    }

    public record InsumoRequest(
            @NotBlank @Size(max = 100) String nombre,
            @NotBlank @Size(max = 20) String unidad,
            @NotNull @PositiveOrZero BigDecimal stockMinimo,
            @Size(max = 60) String skuTienda,
            boolean activo) {}

    public record CrearInsumoRequest(
            @NotBlank @Size(max = 100) String nombre,
            @NotBlank @Size(max = 20) String unidad,
            @NotNull @PositiveOrZero BigDecimal stockInicial,
            @NotNull @PositiveOrZero BigDecimal stockMinimo,
            @Size(max = 60) String skuTienda) {}

    public record AjusteRequest(@NotNull BigDecimal cantidad, @NotBlank @Size(max = 150) String motivo) {}

    @GetMapping
    public List<Insumo> listar() {
        return repo.findAllByOrderByNombreAsc();
    }

    @GetMapping("/bajo-stock")
    public List<Insumo> bajoStock() {
        return repo.findBajoStock();
    }

    @GetMapping("/movimientos")
    public List<MovimientoInventario> movimientos(@RequestParam(required = false) Long insumoId) {
        return insumoId == null ? movimientos.findTop200ByOrderByFechaDesc()
                : movimientos.findTop100ByInsumoIdOrderByFechaDesc(insumoId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Insumo crear(@Valid @RequestBody CrearInsumoRequest req, Authentication auth) {
        if (repo.existsByNombre(req.nombre().trim())) {
            throw ApiException.conflict("Ya existe un insumo llamado " + req.nombre());
        }
        Insumo i = new Insumo();
        i.setNombre(req.nombre().trim());
        i.setUnidad(req.unidad().trim());
        i.setStockMinimo(req.stockMinimo());
        i.setSkuTienda(blankToNull(req.skuTienda()));
        i = repo.save(i);
        if (req.stockInicial().signum() > 0) {
            inventario.mover(i.getId(), TipoMovimiento.AJUSTE, req.stockInicial(), "Stock inicial", auth.getName(), false);
        }
        return i;
    }

    @PutMapping("/{id}")
    @Transactional
    public Insumo editar(@PathVariable Long id, @Valid @RequestBody InsumoRequest req) {
        Insumo i = repo.findById(id).orElseThrow(() -> ApiException.notFound("Insumo"));
        i.setNombre(req.nombre().trim());
        i.setUnidad(req.unidad().trim());
        i.setStockMinimo(req.stockMinimo());
        i.setSkuTienda(blankToNull(req.skuTienda()));
        i.setActivo(req.activo());
        return i;
    }

    /** Ajuste manual: cantidad positiva suma, negativa resta (merma, conteo físico). */
    @PostMapping("/{id}/ajustes")
    @Transactional
    public Insumo ajustar(@PathVariable Long id, @Valid @RequestBody AjusteRequest req, Authentication auth) {
        if (req.cantidad().signum() == 0) {
            throw ApiException.badRequest("La cantidad no puede ser cero");
        }
        return inventario.mover(id, TipoMovimiento.AJUSTE, req.cantidad(), req.motivo(), auth.getName(), false);
    }

    /**
     * Elimina un insumo junto con su historial de movimientos. Si está en una receta o en un
     * pedido a la Tienda no se puede borrar: hay que desactivarlo.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('SUPERADMIN')")
    @Transactional
    public void eliminar(@PathVariable Long id) {
        Insumo i = repo.findById(id).orElseThrow(() -> ApiException.notFound("Insumo"));
        try {
            movimientos.deleteByInsumoId(id);
            repo.delete(i);
            repo.flush();
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("El insumo se usa en recetas o pedidos; desactívalo en lugar de eliminarlo");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
