package mx.edu.utez.cafeteria.insumo;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface InsumoRepository extends JpaRepository<Insumo, Long> {
    List<Insumo> findAllByOrderByNombreAsc();

    @Query("select i from Insumo i where i.activo = true and i.stockActual <= i.stockMinimo order by i.nombre")
    List<Insumo> findBajoStock();

    /** Bloqueo de fila para que dos ventas simultáneas no descuenten mal el stock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Insumo i where i.id = :id")
    Optional<Insumo> findByIdForUpdate(Long id);

    boolean existsByNombre(String nombre);
}
