package mx.edu.utez.cafeteria.integracion;

import java.util.Map;
import mx.edu.utez.cafeteria.integracion.Contratos.*;
import org.springframework.web.bind.annotation.*;

/**
 * Endpoints para OTROS SISTEMAS (protegidos con X-API-KEY, ver ApiKeyFilter).
 * Públicamente: https://davidreds.duckdns.org/pro-1-api/integraciones/...
 */
@RestController
@RequestMapping("/integraciones")
public class IntegracionController {
    private final IntegracionService service;

    public IntegracionController(IntegracionService service) {
        this.service = service;
    }

    /** Webhook de Repartidores (pro-2) cuando cambia el estado de una entrega. */
    @PostMapping("/entregas")
    public Map<String, Object> entregas(@RequestBody WebhookEntrega body) {
        var r = service.webhookEntrega(body);
        return Map.of("recibido", true, "aplicado", r.aplicado(), "detalle", r.detalle());
    }

    /** Webhook de la Tienda (pro-3) cuando cambia el estado de un pedido de insumos. */
    @PostMapping("/pedidos")
    public Map<String, Object> pedidos(@RequestBody WebhookPedido body) {
        var r = service.webhookPedido(body);
        return Map.of("recibido", true, "aplicado", r.aplicado(), "detalle", r.detalle());
    }

    /** Para que los otros equipos prueben su API key: GET /pro-1-api/integraciones/ping */
    @GetMapping("/ping")
    public Map<String, Object> ping() {
        return Map.of("ok", true, "sistema", "pro-1 cafeteria");
    }
}
