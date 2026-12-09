package mx.edu.utez.cafeteria.pedido;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PedidoInsumoRepository extends JpaRepository<PedidoInsumo, Long> {
    List<PedidoInsumo> findTop100ByOrderByFechaDesc();

    List<PedidoInsumo> findByEstadoAndIntentosEnvioLessThan(EstadoPedido estado, int intentos);

    long countByEstadoIn(Collection<EstadoPedido> estados);

    Optional<PedidoInsumo> findByEntregaIdExterna(String entregaIdExterna);

    Optional<PedidoInsumo> findByFolioTienda(String folioTienda);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PedidoInsumo p where p.id = :id")
    Optional<PedidoInsumo> findByIdForUpdate(Long id);
}
