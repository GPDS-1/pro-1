package mx.edu.utez.cafeteria.insumo;

import jakarta.persistence.*;
import java.math.BigDecimal;

/** Materia prima de la cafetería (café en grano, leche, vasos...). */
@Entity
@Table(name = "insumos")
public class Insumo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String nombre;

    /** kg, L, pz... */
    @Column(nullable = false, length = 20)
    private String unidad;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal stockActual = BigDecimal.ZERO;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal stockMinimo = BigDecimal.ZERO;

    /** Código del producto en el catálogo de la Tienda (pro-3). Necesario para pedirlo. */
    @Column(unique = true, length = 60)
    private String skuTienda;

    @Column(nullable = false)
    private boolean activo = true;

    public boolean isBajoStock() {
        return stockActual.compareTo(stockMinimo) <= 0;
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getUnidad() { return unidad; }
    public void setUnidad(String unidad) { this.unidad = unidad; }
    public BigDecimal getStockActual() { return stockActual; }
    public void setStockActual(BigDecimal stockActual) { this.stockActual = stockActual; }
    public BigDecimal getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(BigDecimal stockMinimo) { this.stockMinimo = stockMinimo; }
    public String getSkuTienda() { return skuTienda; }
    public void setSkuTienda(String skuTienda) { this.skuTienda = skuTienda; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
