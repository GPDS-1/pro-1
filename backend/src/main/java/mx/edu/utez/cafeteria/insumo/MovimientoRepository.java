package mx.edu.utez.cafeteria.insumo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovimientoRepository extends JpaRepository<MovimientoInventario, Long> {
    List<MovimientoInventario> findTop200ByOrderByFechaDesc();
    List<MovimientoInventario> findTop100ByInsumoIdOrderByFechaDesc(Long insumoId);
    void deleteByInsumoId(Long insumoId);
}
