package mx.edu.utez.cafeteria.insumo;

import java.math.BigDecimal;
import mx.edu.utez.cafeteria.common.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Único punto que modifica stock: siempre deja un MovimientoInventario. */
@Service
public class InventarioService {
    private final InsumoRepository insumos;
    private final MovimientoRepository movimientos;

    public InventarioService(InsumoRepository insumos, MovimientoRepository movimientos) {
        this.insumos = insumos;
        this.movimientos = movimientos;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Insumo mover(Long insumoId, TipoMovimiento tipo, BigDecimal cantidad, String referencia,
                        String usuario, boolean permitirNegativo) {
        Insumo i = insumos.findByIdForUpdate(insumoId).orElseThrow(() -> ApiException.notFound("Insumo"));
        BigDecimal nuevo = i.getStockActual().add(cantidad);
        if (!permitirNegativo && nuevo.signum() < 0) {
            throw ApiException.conflict("Stock insuficiente de " + i.getNombre() + ": hay "
                    + i.getStockActual().stripTrailingZeros().toPlainString() + " " + i.getUnidad()
                    + " y se necesitan " + cantidad.negate().stripTrailingZeros().toPlainString());
        }
        i.setStockActual(nuevo);
        movimientos.save(new MovimientoInventario(i, tipo, cantidad, referencia, usuario));
        return i;
    }
}
