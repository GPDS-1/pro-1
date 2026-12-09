package mx.edu.utez.cafeteria.producto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.math.BigDecimal;
import mx.edu.utez.cafeteria.insumo.Insumo;

/** Cantidad de un insumo que consume 1 unidad del producto (ej. 0.018 kg de café). */
@Entity
@Table(name = "receta_items", uniqueConstraints = @UniqueConstraint(columnNames = {"producto_id", "insumo_id"}))
public class RecetaItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(optional = false)
    private Producto producto;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JsonIgnoreProperties({"stockMinimo", "skuTienda", "activo", "bajoStock"})
    private Insumo insumo;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal cantidad;

    protected RecetaItem() {}

    public RecetaItem(Producto producto, Insumo insumo, BigDecimal cantidad) {
        this.producto = producto;
        this.insumo = insumo;
        this.cantidad = cantidad;
    }

    public Long getId() { return id; }
    public Producto getProducto() { return producto; }
    public Insumo getInsumo() { return insumo; }
    public BigDecimal getCantidad() { return cantidad; }
}
