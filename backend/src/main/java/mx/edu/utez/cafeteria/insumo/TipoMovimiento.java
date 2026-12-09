package mx.edu.utez.cafeteria.insumo;

public enum TipoMovimiento {
    /** Llegó un pedido de la Tienda (webhook "entregado" o recepción manual). */
    ENTRADA_PEDIDO,
    /** Se descontó por una venta según la receta del producto. */
    SALIDA_VENTA,
    /** Corrección manual del gerente (conteo físico, merma...). */
    AJUSTE
}
