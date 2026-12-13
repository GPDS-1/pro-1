package mx.edu.utez.cafeteria.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cafeteria")
public record CafeteriaProperties(Jwt jwt, Seed seed, Integracion integracion) {

    public record Jwt(String secret, long expirationMinutes) {}

    public record Seed(String adminUsername, String adminPassword, boolean demoData,
                       String superadminUsername, String superadminPassword) {}

    public record Integracion(
            String publicBaseUrl,
            String apiKeyEntrante,
            int timeoutMs,
            long reintentoMs,
            Servicio tienda,
            Servicio repartidores,
            Negocio cafeteria) {

        /** URL a la que Repartidores manda el webhook de estado. */
        public String callbackEntregas() {
            return publicBaseUrl + "/integraciones/entregas";
        }

        /** URL a la que la Tienda manda cambios de estado de un pedido. */
        public String callbackPedidos() {
            return publicBaseUrl + "/integraciones/pedidos";
        }
    }

    public record Servicio(String baseUrl, String apiKey) {
        public boolean configurado() {
            return baseUrl != null && !baseUrl.isBlank() && apiKey != null && !apiKey.isBlank();
        }
    }

    public record Negocio(String nombre, String direccion) {}
}
