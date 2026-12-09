package mx.edu.utez.cafeteria.common;

import java.time.Instant;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Público: https://davidreds.duckdns.org/pro-1-api/health */
@RestController
public class HealthController {
    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "service", "pro-1 cafeteria", "time", Instant.now().toString());
    }
}
