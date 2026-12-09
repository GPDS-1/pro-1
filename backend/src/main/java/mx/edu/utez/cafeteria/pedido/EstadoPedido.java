package mx.edu.utez.cafeteria.pedido;

/** Ciclo de vida de un pedido de insumos a la Tienda (pro-3). */
public enum EstadoPedido {
    /** Guardado aquí, pero la Tienda no respondió. Se reintenta solo. */
    PENDIENTE_ENVIO(0, false),
    /** La Tienda lo recibió (nos devolvió su folio). */
    ENVIADO(1, false),
    /** La Tienda confirmó que lo surte. */
    ACEPTADO(2, false),
    /** Repartidores ya lo lleva en camino. */
    EN_CAMINO(3, false),
    /** Llegó: el stock de la Cafetería ya se sumó. */
    ENTREGADO(4, true),
    RECHAZADO(4, true),
    CANCELADO(4, true);

    private final int orden;
    private final boolean fin;

    EstadoPedido(int orden, boolean fin) {
        this.orden = orden;
        this.fin = fin;
    }

    /** Solo avanza; así un webhook repetido o atrasado no hace daño. */
    public boolean puedePasarA(EstadoPedido nuevo) {
        return !fin && nuevo.orden > orden;
    }

    public boolean isFinal() {
        return fin;
    }
}
