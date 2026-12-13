package mx.edu.utez.cafeteria.config;

import java.math.BigDecimal;
import java.util.List;
import mx.edu.utez.cafeteria.insumo.Insumo;
import mx.edu.utez.cafeteria.insumo.InsumoRepository;
import mx.edu.utez.cafeteria.insumo.MovimientoInventario;
import mx.edu.utez.cafeteria.insumo.MovimientoRepository;
import mx.edu.utez.cafeteria.insumo.TipoMovimiento;
import mx.edu.utez.cafeteria.producto.Producto;
import mx.edu.utez.cafeteria.producto.ProductoRepository;
import mx.edu.utez.cafeteria.producto.RecetaItem;
import mx.edu.utez.cafeteria.usuario.Rol;
import mx.edu.utez.cafeteria.usuario.Usuario;
import mx.edu.utez.cafeteria.usuario.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Datos iniciales: un gerente (si no hay usuarios), el superadmin (si no existe) y un menú de ejemplo (opcional). */
@Component
public class DataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UsuarioRepository usuarios;
    private final InsumoRepository insumos;
    private final MovimientoRepository movimientos;
    private final ProductoRepository productos;
    private final PasswordEncoder encoder;
    private final CafeteriaProperties props;
    private final JdbcTemplate jdbc;

    public DataSeeder(UsuarioRepository usuarios, InsumoRepository insumos, MovimientoRepository movimientos,
                      ProductoRepository productos, PasswordEncoder encoder, CafeteriaProperties props,
                      JdbcTemplate jdbc) {
        this.usuarios = usuarios;
        this.insumos = insumos;
        this.movimientos = movimientos;
        this.productos = productos;
        this.encoder = encoder;
        this.props = props;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ampliarColumnaRol();
        if (usuarios.count() == 0) {
            usuario(props.seed().adminUsername(), "Gerente", props.seed().adminPassword(), Rol.GERENTE);
            log.warn("Se creó el usuario gerente '{}'. Cambia su contraseña.", props.seed().adminUsername());
            if (props.seed().demoData()) {
                usuario("cajero", "Cajero de prueba", "cajero123", Rol.CAJERO);
            }
        }
        crearSuperadmin();
        if (props.seed().demoData() && insumos.count() == 0 && productos.count() == 0) {
            demo();
            log.info("Menú e inventario de ejemplo cargados");
        }
    }

    /**
     * Las bases creadas antes guardaron "rol" como ENUM('CAJERO','GERENTE'), donde SUPERADMIN no cabe.
     * Se cambia a VARCHAR una sola vez; si ya es VARCHAR no hace nada.
     */
    private void ampliarColumnaRol() {
        List<String> tipo = jdbc.queryForList(
                "SELECT data_type FROM information_schema.columns WHERE table_schema = DATABASE() "
                        + "AND table_name = 'usuarios' AND column_name = 'rol'", String.class);
        if (!tipo.isEmpty() && tipo.get(0).equalsIgnoreCase("enum")) {
            jdbc.execute("ALTER TABLE usuarios MODIFY COLUMN rol VARCHAR(20) NOT NULL");
            log.info("Columna usuarios.rol cambiada a VARCHAR(20)");
        }
    }

    /** Crea el superadmin si hay contraseña configurada y todavía no existe. */
    private void crearSuperadmin() {
        String username = props.seed().superadminUsername();
        String password = props.seed().superadminPassword();
        if (password == null || password.isBlank()) {
            log.warn("SUPERADMIN_PASSWORD vacío: no se crea el usuario superadmin");
            return;
        }
        if (!usuarios.existsByUsername(username)) {
            usuario(username, "Super administrador", password, Rol.SUPERADMIN);
            log.info("Se creó el usuario superadmin '{}'", username);
        }
    }

    private void usuario(String username, String nombre, String pass, Rol rol) {
        Usuario u = new Usuario();
        u.setUsername(username);
        u.setNombre(nombre);
        u.setPasswordHash(encoder.encode(pass));
        u.setRol(rol);
        usuarios.save(u);
    }

    private void demo() {
        Insumo cafe = insumo("Café en grano", "kg", "5", "1", "CAFE-GRANO-1KG");
        Insumo leche = insumo("Leche entera", "L", "20", "5", "LECHE-ENTERA-1L");
        Insumo vaso = insumo("Vaso desechable 12oz", "pz", "200", "50", "VASO-12OZ");
        Insumo pan = insumo("Pan para sándwich", "pz", "40", "10", "PAN-SANDWICH");
        Insumo jamon = insumo("Jamón", "kg", "3", "1", "JAMON-1KG");
        Insumo queso = insumo("Queso manchego", "kg", "2", "0.5", "QUESO-MANCHEGO-1KG");
        Insumo azucar = insumo("Azúcar", "kg", "4", "1", "AZUCAR-1KG");
        Insumo chocolate = insumo("Chocolate en polvo", "kg", "0.8", "1", "CHOCOLATE-POLVO-1KG");

        producto("Café americano", "Bebidas calientes", "25", List.of(r(cafe, "0.018"), r(vaso, "1")));
        producto("Café con leche", "Bebidas calientes", "32", List.of(r(cafe, "0.018"), r(leche, "0.2"), r(vaso, "1")));
        producto("Capuchino", "Bebidas calientes", "38", List.of(r(cafe, "0.018"), r(leche, "0.25"), r(vaso, "1")));
        producto("Chocolate caliente", "Bebidas calientes", "35", List.of(r(chocolate, "0.03"), r(leche, "0.25"), r(azucar, "0.01"), r(vaso, "1")));
        producto("Sándwich de jamón y queso", "Comida", "45", List.of(r(pan, "2"), r(jamon, "0.06"), r(queso, "0.04")));
        producto("Sándwich de queso", "Comida", "38", List.of(r(pan, "2"), r(queso, "0.06")));
    }

    private record R(Insumo insumo, BigDecimal cantidad) {}

    private static R r(Insumo i, String c) {
        return new R(i, new BigDecimal(c));
    }

    private Insumo insumo(String nombre, String unidad, String stock, String minimo, String sku) {
        Insumo i = new Insumo();
        i.setNombre(nombre);
        i.setUnidad(unidad);
        i.setStockActual(new BigDecimal(stock));
        i.setStockMinimo(new BigDecimal(minimo));
        i.setSkuTienda(sku);
        i = insumos.save(i);
        movimientos.save(new MovimientoInventario(i, TipoMovimiento.AJUSTE, i.getStockActual(), "Stock inicial (demo)", "sistema"));
        return i;
    }

    private void producto(String nombre, String categoria, String precio, List<R> receta) {
        Producto p = new Producto();
        p.setNombre(nombre);
        p.setCategoria(categoria);
        p.setPrecio(new BigDecimal(precio));
        for (R r : receta) {
            p.getReceta().add(new RecetaItem(p, r.insumo(), r.cantidad()));
        }
        productos.save(p);
    }
}
