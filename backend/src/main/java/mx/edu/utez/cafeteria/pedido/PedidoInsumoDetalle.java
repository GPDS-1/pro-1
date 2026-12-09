package mx.edu.utez.cafeteria.pedido;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.math.BigDecimal;
import mx.edu.utez.cafeteria.insumo.Insumo;

@Entity
@Table(name = "pedido_insumo_detalles")
public class PedidoInsumoDetalle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(optional = false)
    private PedidoInsumo pedido;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JsonIgnoreProperties({"stockMinimo", "activo"})
    private Insumo insumo;

    /** SKU de la Tienda al momento de pedir. */
    @Column(nullable = false, length = 60)
    private String sku;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal cantidad;

    protected PedidoInsumoDetalle() {}

    public PedidoInsumoDetalle(PedidoInsumo pedido, Insumo insumo, BigDecimal cantidad) {
        this.pedido = pedido;
        this.insumo = insumo;
        this.sku = insumo.getSkuTienda();
        this.cantidad = cantidad;
    }

    public Long getId() { return id; }
    public Insumo getInsumo() { return insumo; }
    public String getSku() { return sku; }
    public BigDecimal getCantidad() { return cantidad; }
}
