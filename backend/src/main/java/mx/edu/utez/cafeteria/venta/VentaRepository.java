package mx.edu.utez.cafeteria.venta;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface VentaRepository extends JpaRepository<Venta, Long> {
    List<Venta> findByFechaBetweenOrderByFechaDesc(Instant desde, Instant hasta);

    List<Venta> findByFechaBetweenAndCajeroOrderByFechaDesc(Instant desde, Instant hasta, String cajero);

    List<Venta> findByTipoAndEstadoAndEstadoEntregaInOrderByFechaDesc(
            TipoVenta tipo, EstadoVenta estado, List<EstadoEntrega> estados);

    List<Venta> findByEstadoEntregaAndEstadoAndIntentosEnvioLessThan(
            EstadoEntrega estadoEntrega, EstadoVenta estado, int intentos);

    Optional<Venta> findByEntregaIdExterna(String entregaIdExterna);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Venta v where v.id = :id")
    Optional<Venta> findByIdForUpdate(Long id);
}
