package mx.edu.utez.cafeteria.insumo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/** Bitácora de todo cambio de stock: entradas, salidas y ajustes. */
@Entity
@Table(name = "movimientos_inventario", indexes = @Index(columnList = "fecha"))
public class MovimientoInventario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JsonIgnoreProperties({"stockMinimo", "activo"})
    private Insumo insumo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoMovimiento tipo;

    /** Positivo = entrada, negativo = salida. */
    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal cantidad;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal stockResultante;

    /** "VENTA-12", "PEDIDO-5", motivo del ajuste... */
    @Column(length = 200)
    private String referencia;

    @Column(length = 50)
    private String usuario;

    @Column(nullable = false)
    private Instant fecha = Instant.now();

    protected MovimientoInventario() {}

    public MovimientoInventario(Insumo insumo, TipoMovimiento tipo, BigDecimal cantidad, String referencia, String usuario) {
        this.insumo = insumo;
        this.tipo = tipo;
        this.cantidad = cantidad;
        this.stockResultante = insumo.getStockActual();
        this.referencia = referencia;
        this.usuario = usuario;
    }

    public Long getId() { return id; }
    public Insumo getInsumo() { return insumo; }
    public TipoMovimiento getTipo() { return tipo; }
    public BigDecimal getCantidad() { return cantidad; }
    public BigDecimal getStockResultante() { return stockResultante; }
    public String getReferencia() { return referencia; }
    public String getUsuario() { return usuario; }
    public Instant getFecha() { return fecha; }
}
