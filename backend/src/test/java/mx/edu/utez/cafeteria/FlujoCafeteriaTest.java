package mx.edu.utez.cafeteria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import mx.edu.utez.cafeteria.insumo.InsumoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "cafeteria.integracion.api-key-entrante=test-key",
        "cafeteria.integracion.tienda.api-key=",
        "cafeteria.integracion.repartidores.api-key="})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class FlujoCafeteriaTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired InsumoRepository insumos;

    private String login(String u, String p) throws Exception {
        String body = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + u + "\",\"password\":\"" + p + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asText();
    }

    private BigDecimal stock(String nombre) {
        return insumos.findAll().stream().filter(i -> i.getNombre().equals(nombre)).findFirst().orElseThrow()
                .getStockActual();
    }

    @Test
    void healthEsPublico() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void seguridadPorRol() throws Exception {
        mvc.perform(get("/productos")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"gerente\",\"password\":\"mala\"}")).andExpect(status().isUnauthorized());
        String cajero = login("cajero", "cajero123");
        mvc.perform(get("/productos").header("Authorization", cajero)).andExpect(status().isOk());
        mvc.perform(get("/insumos").header("Authorization", cajero)).andExpect(status().isForbidden());
        mvc.perform(get("/reportes/resumen").header("Authorization", cajero)).andExpect(status().isForbidden());
        // Webhooks: solo con API key, nunca con JWT
        mvc.perform(post("/integraciones/entregas").header("Authorization", cajero)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/integraciones/ping").header("X-API-KEY", "test-key")).andExpect(status().isOk());
    }

    @Test
    void flujoCompleto() throws Exception {
        String gerente = login("gerente", "gerente123");
        String cajero = login("cajero", "cajero123");

        JsonNode productos = json.readTree(mvc.perform(get("/productos?soloActivos=true").header("Authorization", cajero))
                .andReturn().getResponse().getContentAsString());
        long americano = 0;
        for (JsonNode p : productos) if (p.get("nombre").asText().equals("Café americano")) americano = p.get("id").asLong();

        // 1) Venta de mostrador: 2 americanos -> descuenta 0.036 kg de café y 2 vasos
        BigDecimal cafeAntes = stock("Café en grano");
        BigDecimal vasosAntes = stock("Vaso desechable 12oz");
        mvc.perform(post("/ventas").header("Authorization", cajero).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"MOSTRADOR\",\"metodoPago\":\"EFECTIVO\",\"lineas\":[{\"productoId\":" + americano + ",\"cantidad\":2}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(50.0));
        assertThat(stock("Café en grano")).isEqualByComparingTo(cafeAntes.subtract(new BigDecimal("0.036")));
        assertThat(stock("Vaso desechable 12oz")).isEqualByComparingTo(vasosAntes.subtract(BigDecimal.valueOf(2)));

        // 2) Venta con entrega a oficina: Repartidores no está configurado -> queda PENDIENTE_ENVIO (no falla la venta)
        String v = mvc.perform(post("/ventas").header("Authorization", cajero).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"ENTREGA\",\"metodoPago\":\"TARJETA\",\"destino\":\"Edificio D, oficina 3\",\"lineas\":[{\"productoId\":" + americano + ",\"cantidad\":1}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estadoEntrega").value("PENDIENTE_ENVIO"))
                .andReturn().getResponse().getContentAsString();
        long ventaId = json.readTree(v).get("id").asLong();

        // Webhook de Repartidores sobre esa venta
        mvc.perform(post("/integraciones/entregas").header("X-API-KEY", "test-key").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entregaId\":\"77\",\"referenciaExterna\":\"CAF-VENTA-" + ventaId + "\",\"estado\":\"EN_CAMINO\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.aplicado").value(true));
        mvc.perform(get("/ventas/" + ventaId).header("Authorization", gerente))
                .andExpect(jsonPath("$.estadoEntrega").value("EN_CAMINO"))
                .andExpect(jsonPath("$.entregaIdExterna").value("77"));

        // 3) Pedido de insumos a la Tienda (Tienda sin configurar -> PENDIENTE_ENVIO)
        long cafeId = insumos.findAll().stream().filter(i -> i.getNombre().equals("Café en grano")).findFirst().orElseThrow().getId();
        String p = mvc.perform(post("/pedidos-insumos").header("Authorization", gerente).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\":[{\"insumoId\":" + cafeId + ",\"cantidad\":3}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE_ENVIO"))
                .andReturn().getResponse().getContentAsString();
        long pedidoId = json.readTree(p).get("id").asLong();

        // 4) Repartidores avisa ENTREGADO dos veces (reintento / Background Sync): el stock sube UNA vez
        BigDecimal cafeAntesPedido = stock("Café en grano");
        String webhook = "{\"entregaId\":\"501\",\"referenciaExterna\":\"CAF-PEDIDO-" + pedidoId + "\",\"estado\":\"ENTREGADO\"}";
        mvc.perform(post("/integraciones/entregas").header("X-API-KEY", "test-key").contentType(MediaType.APPLICATION_JSON).content(webhook))
                .andExpect(status().isOk()).andExpect(jsonPath("$.aplicado").value(true));
        mvc.perform(post("/integraciones/entregas").header("X-API-KEY", "test-key").contentType(MediaType.APPLICATION_JSON).content(webhook))
                .andExpect(status().isOk()).andExpect(jsonPath("$.aplicado").value(false));
        assertThat(stock("Café en grano")).isEqualByComparingTo(cafeAntesPedido.add(BigDecimal.valueOf(3)));

        // Recepción manual ya no aplica
        mvc.perform(post("/pedidos-insumos/" + pedidoId + "/recibir").header("Authorization", gerente))
                .andExpect(status().isConflict());

        // 5) Reportes
        mvc.perform(get("/reportes/resumen").header("Authorization", gerente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroVentas").value(2));

        // 6) Webhook con referencia inexistente -> 404 claro para el otro equipo
        mvc.perform(post("/integraciones/entregas").header("X-API-KEY", "test-key").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"referenciaExterna\":\"CAF-PEDIDO-9999\",\"estado\":\"ENTREGADO\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void ventaSinStockSeRechazaYNoDescuentaNada() throws Exception {
        String gerente = login("gerente", "gerente123");
        JsonNode productos = json.readTree(mvc.perform(get("/productos").header("Authorization", gerente))
                .andReturn().getResponse().getContentAsString());
        long chocolate = 0;
        for (JsonNode p : productos) if (p.get("nombre").asText().equals("Chocolate caliente")) chocolate = p.get("id").asLong();
        BigDecimal leche = stock("Leche entera");
        // 0.8 kg de chocolate / 0.03 por taza = 26 tazas; pedir 100 debe fallar
        mvc.perform(post("/ventas").header("Authorization", gerente).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"MOSTRADOR\",\"metodoPago\":\"EFECTIVO\",\"lineas\":[{\"productoId\":" + chocolate + ",\"cantidad\":100}]}"))
                .andExpect(status().isConflict());
        assertThat(stock("Leche entera")).isEqualByComparingTo(leche);
    }
}
