package mx.edu.utez.cafeteria.integracion;

import java.time.Duration;
import java.util.List;
import mx.edu.utez.cafeteria.config.CafeteriaProperties;
import mx.edu.utez.cafeteria.integracion.Contratos.*;
import mx.edu.utez.cafeteria.security.ApiKeyFilter;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Llamadas HTTP a Tienda y Repartidores por la URL pública (https://juanma021.duckdns.org/pro-N-api/...),
 * con X-API-KEY y timeouts cortos para que la Cafetería nunca se quede colgada.
 */
@Component
public class ClientesExternos {
    private final CafeteriaProperties.Integracion cfg;
    private final RestClient tienda;
    private final RestClient repartidores;

    public ClientesExternos(CafeteriaProperties props, RestClient.Builder builder) {
        this.cfg = props.integracion();
        var rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(Duration.ofMillis(cfg.timeoutMs()));
        rf.setReadTimeout(Duration.ofMillis(cfg.timeoutMs()));
        // Buffering: manda Content-Length en vez de "chunked"; algunos servidores no leen cuerpos chunked.
        var buffered = new BufferingClientHttpRequestFactory(rf);
        this.tienda = builder.clone().requestFactory(buffered)
                .baseUrl(nz(cfg.tienda().baseUrl()))
                .defaultHeader(ApiKeyFilter.HEADER, nz(cfg.tienda().apiKey()))
                .build();
        this.repartidores = builder.clone().requestFactory(buffered)
                .baseUrl(nz(cfg.repartidores().baseUrl()))
                .defaultHeader(ApiKeyFilter.HEADER, nz(cfg.repartidores().apiKey()))
                .build();
    }

    public boolean tiendaConfigurada() {
        return cfg.tienda().configurado();
    }

    public boolean repartidoresConfigurado() {
        return cfg.repartidores().configurado();
    }

    public PedidoTiendaResponse crearPedidoTienda(PedidoTiendaRequest req) {
        return tienda.post().uri("/integraciones/pedidos")
                .contentType(MediaType.APPLICATION_JSON).body(req)
                .retrieve().body(PedidoTiendaResponse.class);
    }

    public List<ProductoTienda> catalogoTienda() {
        return tienda.get().uri("/integraciones/catalogo")
                .retrieve().body(new ParameterizedTypeReference<>() {});
    }

    public EntregaResponse crearEntrega(EntregaRequest req) {
        return repartidores.post().uri("/integraciones/entregas")
                .contentType(MediaType.APPLICATION_JSON).body(req)
                .retrieve().body(EntregaResponse.class);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
