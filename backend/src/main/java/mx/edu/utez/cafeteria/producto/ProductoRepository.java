package mx.edu.utez.cafeteria.producto;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    List<Producto> findAllByOrderByCategoriaAscNombreAsc();
    List<Producto> findByActivoTrueOrderByCategoriaAscNombreAsc();
    boolean existsByNombre(String nombre);

    @Query("select distinct p.categoria from Producto p order by p.categoria")
    List<String> categorias();
}
