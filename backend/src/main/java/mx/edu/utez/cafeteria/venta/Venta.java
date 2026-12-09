package mx.edu.utez.cafeteria.venta;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ventas", indexes = {@Index(columnList = "fecha"), @Index(columnList = "estadoEntrega")})
public class Venta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant fecha = Instant.now();

    /** username de quien cobró. */
    @Column(nullable = false, length = 50)
    private String cajero;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoVenta tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MetodoPago metodoPago;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoVenta estado = EstadoVenta.PAGADA;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<VentaDetalle> detalles = new ArrayList<>();

    // ---- Solo para tipo ENTREGA (comida a oficinas) ----
    @Column(length = 200)
    private String destino;

    @Column(length = 100)
    private String contacto;

    @Column(length = 20)
    private String telefono;

    @Column(length = 255)
    private String notas;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private EstadoEntrega estadoEntrega;

    /** id de la entrega en Repartidores (pro-2). */
    @Column(length = 60)
    private String entregaIdExterna;

    private int intentosEnvio;

    @Column(length = 255)
    private String ultimoErrorIntegracion;

    private Instant actualizadoEn;

    public String referenciaExterna() {
        return "CAF-VENTA-" + id;
    }

    public Long getId() { return id; }
    public Instant getFecha() { return fecha; }
    public String getCajero() { return cajero; }
    public void setCajero(String cajero) { this.cajero = cajero; }
    public TipoVenta getTipo() { return tipo; }
    public void setTipo(TipoVenta tipo) { this.tipo = tipo; }
    public MetodoPago getMetodoPago() { return metodoPago; }
    public void setMetodoPago(MetodoPago metodoPago) { this.metodoPago = metodoPago; }
    public EstadoVenta getEstado() { return estado; }
    public void setEstado(EstadoVenta estado) { this.estado = estado; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public List<VentaDetalle> getDetalles() { return detalles; }
    public String getDestino() { return destino; }
    public void setDestino(String destino) { this.destino = destino; }
    public String getContacto() { return contacto; }
    public void setContacto(String contacto) { this.contacto = contacto; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public String getNotas() { return notas; }
    public void setNotas(String notas) { this.notas = notas; }
    public EstadoEntrega getEstadoEntrega() { return estadoEntrega; }
    public void setEstadoEntrega(EstadoEntrega estadoEntrega) { this.estadoEntrega = estadoEntrega; this.actualizadoEn = Instant.now(); }
    public String getEntregaIdExterna() { return entregaIdExterna; }
    public void setEntregaIdExterna(String entregaIdExterna) { this.entregaIdExterna = entregaIdExterna; }
    public int getIntentosEnvio() { return intentosEnvio; }
    public void setIntentosEnvio(int intentosEnvio) { this.intentosEnvio = intentosEnvio; }
    public String getUltimoErrorIntegracion() { return ultimoErrorIntegracion; }
    public void setUltimoErrorIntegracion(String e) { this.ultimoErrorIntegracion = e == null ? null : e.substring(0, Math.min(e.length(), 255)); }
    public Instant getActualizadoEn() { return actualizadoEn; }
}
