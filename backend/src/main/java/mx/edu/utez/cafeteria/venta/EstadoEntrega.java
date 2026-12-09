package mx.edu.utez.cafeteria.venta;

/** Estado de una entrega de comida hecha por Repartidores. */
public enum EstadoEntrega {
    /** Aún no se pudo registrar en Repartidores (caído o sin configurar). Se reintenta solo. */
    PENDIENTE_ENVIO(0, false),
    SOLICITADA(1, false),
    ASIGNADA(2, false),
    EN_CAMINO(3, false),
    ENTREGADO(4, true),
    CANCELADA(4, true);

    private final int orden;
    private final boolean fin;

    EstadoEntrega(int orden, boolean fin) {
        this.orden = orden;
        this.fin = fin;
    }

    /** Solo se avanza: un webhook repetido o atrasado no regresa el estado. */
    public boolean puedePasarA(EstadoEntrega nuevo) {
        return !fin && nuevo.orden > orden;
    }

    public boolean isFinal() {
        return fin;
    }
}
