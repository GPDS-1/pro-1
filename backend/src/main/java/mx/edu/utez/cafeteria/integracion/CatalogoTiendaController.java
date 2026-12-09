package mx.edu.utez.cafeteria.integracion;

import java.util.List;
import java.util.Map;
import mx.edu.utez.cafeteria.config.CafeteriaProperties;
import mx.edu.utez.cafeteria.integracion.Contratos.ProductoTienda;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Para el gerente (JWT): consultar el catálogo de la Tienda y el estado de las integraciones. */
@RestController
public class CatalogoTiendaController {
    private final IntegracionService service;
    private final ClientesExternos clientes;
    private final CafeteriaProperties props;

    public CatalogoTiendaController(IntegracionService service, ClientesExternos clientes, CafeteriaProperties props) {
        this.service = service;
        this.clientes = clientes;
        this.props = props;
    }

    @GetMapping("/tienda/catalogo")
    public List<ProductoTienda> catalogo() {
        return service.catalogoTienda();
    }

    @GetMapping("/integraciones-estado")
    public Map<String, Object> estado() {
        var i = props.integracion();
        return Map.of(
                "tienda", Map.of("configurada", clientes.tiendaConfigurada(), "url", String.valueOf(i.tienda().baseUrl())),
                "repartidores", Map.of("configurado", clientes.repartidoresConfigurado(), "url", String.valueOf(i.repartidores().baseUrl())),
                "callbackEntregas", i.callbackEntregas(),
                "callbackPedidos", i.callbackPedidos());
    }
}
