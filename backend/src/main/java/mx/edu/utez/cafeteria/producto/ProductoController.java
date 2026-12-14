package mx.edu.utez.cafeteria.producto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import mx.edu.utez.cafeteria.common.ApiException;
import mx.edu.utez.cafeteria.insumo.Insumo;
import mx.edu.utez.cafeteria.insumo.InsumoRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Menú. GET: cajero y gerente. Escritura: gerente. Eliminar: superadmin. */
@RestController
public class ProductoController {
    private final ProductoRepository repo;
    private final InsumoRepository insumos;

    public ProductoController(ProductoRepository repo, InsumoRepository insumos) {
        this.repo = repo;
        this.insumos = insumos;
    }

    public record RecetaItemRequest(@NotNull Long insumoId, @NotNull @Positive BigDecimal cantidad) {}

    public record ProductoRequest(
            @NotBlank @Size(max = 100) String nombre,
            @Size(max = 255) String descripcion,
            @NotBlank @Size(max = 50) String categoria,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 8, fraction = 2) BigDecimal precio,
            boolean activo,
            @Valid List<RecetaItemRequest> receta) {}

    /** ?soloActivos=true lo usa el punto de venta. */
    @GetMapping("/productos")
    public List<Producto> listar(@RequestParam(defaultValue = "false") boolean soloActivos) {
        return soloActivos ? repo.findByActivoTrueOrderByCategoriaAscNombreAsc()
                : repo.findAllByOrderByCategoriaAscNombreAsc();
    }

    @GetMapping("/productos/{id}")
    public Producto obtener(@PathVariable Long id) {
        return repo.findById(id).orElseThrow(() -> ApiException.notFound("Producto"));
    }

    @GetMapping("/categorias")
    public List<String> categorias() {
        return repo.categorias();
    }

    @PostMapping("/productos")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Producto crear(@Valid @RequestBody ProductoRequest req) {
        if (repo.existsByNombre(req.nombre().trim())) {
            throw ApiException.conflict("Ya existe un producto llamado " + req.nombre());
        }
        Producto p = new Producto();
        aplicar(p, req);
        return repo.save(p);
    }

    @PutMapping("/productos/{id}")
    @Transactional
    public Producto editar(@PathVariable Long id, @Valid @RequestBody ProductoRequest req) {
        Producto p = repo.findById(id).orElseThrow(() -> ApiException.notFound("Producto"));
        // Hibernate inserta antes de borrar: se vacía la receta y se hace flush primero
        // para no chocar con la restricción única (producto, insumo).
        p.getReceta().clear();
        repo.flush();
        aplicar(p, req);
        return p;
    }

    /** Elimina el producto y su receta. Las ventas pasadas guardan su propio nombre y precio. */
    @DeleteMapping("/productos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('SUPERADMIN')")
    @Transactional
    public void eliminar(@PathVariable Long id) {
        Producto p = repo.findById(id).orElseThrow(() -> ApiException.notFound("Producto"));
        try {
            repo.delete(p);
            repo.flush();
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("El producto tiene registros asociados; ocúltalo en lugar de eliminarlo");
        }
    }

    private void aplicar(Producto p, ProductoRequest req) {
        p.setNombre(req.nombre().trim());
        p.setDescripcion(req.descripcion());
        p.setCategoria(req.categoria().trim());
        p.setPrecio(req.precio());
        p.setActivo(req.activo());
        if (req.receta() != null) {
            Set<Long> vistos = new HashSet<>();
            for (RecetaItemRequest r : req.receta()) {
                if (!vistos.add(r.insumoId())) {
                    throw ApiException.badRequest("Un insumo aparece dos veces en la receta");
                }
                Insumo i = insumos.findById(r.insumoId()).orElseThrow(() -> ApiException.notFound("Insumo"));
                p.getReceta().add(new RecetaItem(p, i, r.cantidad()));
            }
        }
    }
}
