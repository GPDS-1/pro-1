package mx.edu.utez.cafeteria.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import mx.edu.utez.cafeteria.common.ApiException;
import mx.edu.utez.cafeteria.security.JwtService;
import mx.edu.utez.cafeteria.usuario.Usuario;
import mx.edu.utez.cafeteria.usuario.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Login propio de la Cafetería. */
@RestController
@RequestMapping("/auth")
public class AuthController {
    private final AuthenticationManager authManager;
    private final UsuarioRepository repo;
    private final JwtService jwt;

    public AuthController(AuthenticationManager authManager, UsuarioRepository repo, JwtService jwt) {
        this.authManager = authManager;
        this.repo = repo;
        this.jwt = jwt;
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}

    public record LoginResponse(String token, long expiraEnMinutos, Usuario usuario) {}

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        authManager.authenticate(new UsernamePasswordAuthenticationToken(req.username(), req.password()));
        Usuario u = repo.findByUsername(req.username()).orElseThrow();
        return new LoginResponse(jwt.generar(u), jwt.getExpirationMinutes(), u);
    }

    @GetMapping("/me")
    public Usuario me(Authentication auth) {
        Usuario u = repo.findByUsername(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Sesión inválida"));
        if (!u.isActivo()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Usuario desactivado");
        }
        return u;
    }
}
