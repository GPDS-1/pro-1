package mx.edu.utez.cafeteria.pedido;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Compra de insumos a la Tienda (pro-3). */
@Entity
@Table(name = "pedidos_insumos", indexes = @Index(columnList = "estado"))
public class PedidoInsumo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant fecha = Instant.now();

    @Column(nullable = false, length = 50)
    private String creadoPor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPedido estado = EstadoPedido.PENDIENTE_ENVIO;

    @Column(length = 255)
    private String notas;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<PedidoInsumoDetalle> detalles = new ArrayList<>();

    /** id/folio del pedido en la Tienda. */
    @Column(length = 60)
    private String folioTienda;

    /** id de la entrega en Repartidores (llega en el webhook). */
    @Column(length = 60)
    private String entregaIdExterna;

    /** Último estado logístico reportado por Repartidores (PENDIENTE, ASIGNADA...). */
    @Column(length = 30)
    private String estadoLogistica;

    private int intentosEnvio;

    @Column(length = 255)
    private String ultimoErrorIntegracion;

    private Instant fechaEntrega;

    /** WEBHOOK_REPARTIDORES, WEBHOOK_TIENDA o MANUAL:<usuario>. */
    @Column(length = 80)
    private String recibidoPor;

    private Instant actualizadoEn;

    public String referenciaExterna() {
        return "CAF-PEDIDO-" + id;
    }

    public Long getId() { return id; }
    public Instant getFecha() { return fecha; }
    public String getCreadoPor() { return creadoPor; }
    public void setCreadoPor(String creadoPor) { this.creadoPor = creadoPor; }
    public EstadoPedido getEstado() { return estado; }
    public void setEstado(EstadoPedido estado) { this.estado = estado; this.actualizadoEn = Instant.now(); }
    public String getNotas() { return notas; }
    public void setNotas(String notas) { this.notas = notas; }
    public List<PedidoInsumoDetalle> getDetalles() { return detalles; }
    public String getFolioTienda() { return folioTienda; }
    public void setFolioTienda(String folioTienda) { this.folioTienda = folioTienda; }
    public String getEntregaIdExterna() { return entregaIdExterna; }
    public void setEntregaIdExterna(String entregaIdExterna) { this.entregaIdExterna = entregaIdExterna; }
    public String getEstadoLogistica() { return estadoLogistica; }
    public void setEstadoLogistica(String estadoLogistica) { this.estadoLogistica = estadoLogistica; this.actualizadoEn = Instant.now(); }
    public int getIntentosEnvio() { return intentosEnvio; }
    public void setIntentosEnvio(int intentosEnvio) { this.intentosEnvio = intentosEnvio; }
    public String getUltimoErrorIntegracion() { return ultimoErrorIntegracion; }
    public void setUltimoErrorIntegracion(String e) { this.ultimoErrorIntegracion = e == null ? null : e.substring(0, Math.min(e.length(), 255)); }
    public Instant getFechaEntrega() { return fechaEntrega; }
    public void setFechaEntrega(Instant fechaEntrega) { this.fechaEntrega = fechaEntrega; }
    public String getRecibidoPor() { return recibidoPor; }
    public void setRecibidoPor(String recibidoPor) { this.recibidoPor = recibidoPor; }
    public Instant getActualizadoEn() { return actualizadoEn; }
}
