package mx.edu.utez.cafeteria.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import mx.edu.utez.cafeteria.config.CafeteriaProperties;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autenticación entre sistemas: las rutas /integraciones/** exigen el header
 * X-API-KEY con la llave que la Cafetería le dio a Tienda y Repartidores.
 */
@Component
public class ApiKeyFilter extends OncePerRequestFilter {
    public static final String HEADER = "X-API-KEY";
    private final byte[] expected;

    public ApiKeyFilter(CafeteriaProperties props) {
        String k = props.integracion().apiKeyEntrante();
        this.expected = k == null ? new byte[0] : k.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/integraciones/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String provided = req.getHeader(HEADER);
        boolean ok = expected.length > 0 && provided != null
                && MessageDigest.isEqual(expected, provided.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.setContentType("application/json");
            res.getWriter().write("{\"status\":401,\"error\":\"X-API-KEY inválida o ausente\"}");
            return;
        }
        var auth = new UsernamePasswordAuthenticationToken(
                "sistema-externo", null, List.of(new SimpleGrantedAuthority("ROLE_SISTEMA")));
        SecurityContextHolder.getContext().setAuthentication(auth);
        chain.doFilter(req, res);
    }
}
