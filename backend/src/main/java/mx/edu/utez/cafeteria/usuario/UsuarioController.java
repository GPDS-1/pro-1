package mx.edu.utez.cafeteria.usuario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import mx.edu.utez.cafeteria.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Gestión de cajeros y gerentes (solo GERENTE). */
@RestController
@RequestMapping("/usuarios")
public class UsuarioController {
    private final UsuarioRepository repo;
    private final PasswordEncoder encoder;

    public UsuarioController(UsuarioRepository repo, PasswordEncoder encoder) {
        this.repo = repo;
        this.encoder = encoder;
    }

    public record CrearUsuario(
            @NotBlank @Size(min = 3, max = 50) String username,
            @NotBlank @Size(max = 100) String nombre,
            @NotBlank @Size(min = 6, max = 100) String password,
            @NotNull Rol rol) {}

    public record EditarUsuario(
            @NotBlank @Size(max = 100) String nombre,
            @NotNull Rol rol,
            boolean activo,
            @Size(min = 6, max = 100) String password) {}

    @GetMapping
    public List<Usuario> listar() {
        return repo.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Usuario crear(@Valid @RequestBody CrearUsuario req) {
        if (repo.existsByUsername(req.username())) {
            throw ApiException.conflict("El usuario '" + req.username() + "' ya existe");
        }
        Usuario u = new Usuario();
        u.setUsername(req.username().trim());
        u.setNombre(req.nombre().trim());
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRol(req.rol());
        return repo.save(u);
    }

    @PutMapping("/{id}")
    @Transactional
    public Usuario editar(@PathVariable Long id, @Valid @RequestBody EditarUsuario req, Authentication auth) {
        Usuario u = repo.findById(id).orElseThrow(() -> ApiException.notFound("Usuario"));
        boolean dejaDeSerGerenteActivo = u.getRol() == Rol.GERENTE && u.isActivo()
                && (req.rol() != Rol.GERENTE || !req.activo());
        if (dejaDeSerGerenteActivo && repo.countByRolAndActivoTrue(Rol.GERENTE) <= 1) {
            throw ApiException.badRequest("Debe quedar al menos un gerente activo");
        }
        if (u.getUsername().equals(auth.getName()) && !req.activo()) {
            throw ApiException.badRequest("No puedes desactivar tu propio usuario");
        }
        u.setNombre(req.nombre().trim());
        u.setRol(req.rol());
        u.setActivo(req.activo());
        if (req.password() != null && !req.password().isBlank()) {
            u.setPasswordHash(encoder.encode(req.password()));
        }
        return u;
    }
}
