package com.agroveterinaria.gestion.reporte;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** Un producto o servicio dentro de una venta, con lo necesario para saber cuánto dejó. */
public record LineaVendida(Long ventaId, LocalDateTime fecha, String producto, String presentacion, String servicio,
                           BigDecimal vendida, BigDecimal devuelta, BigDecimal subtotal,
                           BigDecimal costoUnitario, BigDecimal costoBaseActual, BigDecimal factor) {

    public String nombre() {
        return servicio != null ? servicio : producto + " (" + presentacion + ")";
    }

    public BigDecimal cantidad() {
        return vendida.subtract(devuelta);
    }

    /** La venta no guardó su costo: se usa el que tiene hoy el producto. */
    public boolean costoAproximado() {
        return servicio == null && costoUnitario == null;
    }

    public BigDecimal costo() {
        if (servicio != null) return BigDecimal.ZERO;
        BigDecimal unitario = costoUnitario != null ? costoUnitario : costoBaseActual.multiply(factor);
        return unitario.multiply(cantidad()).setScale(2, RoundingMode.HALF_UP);
    }
}
