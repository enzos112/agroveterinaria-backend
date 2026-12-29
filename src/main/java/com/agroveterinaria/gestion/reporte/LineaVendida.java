package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.model.DetalleVenta;
import com.agroveterinaria.gestion.model.Producto;
import com.agroveterinaria.gestion.model.VarianteProducto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** Un producto o servicio dentro de una venta, con lo necesario para saber cuánto dejó. */
public record LineaVendida(Long ventaId, LocalDateTime fecha, String producto, String presentacion, String servicio,
                           BigDecimal vendida, BigDecimal devuelta, BigDecimal subtotal,
                           BigDecimal costoUnitario, BigDecimal costoBaseActual, BigDecimal factor, Long productoId, String categoria) {

    /** La misma cuenta que DetalleVentaRepository.vendidoEntre, a partir del detalle ya cargado. */
    public static LineaVendida de(DetalleVenta d) {
        VarianteProducto v = d.getVariante();
        Producto p = v == null ? null : v.getProducto();
        return new LineaVendida(d.getVenta().getId(), d.getVenta().getFechaVenta(), p == null ? null : p.nombreConMedida(),
                v == null ? null : v.getNombreVariante(), d.getServicio() == null ? null : d.getServicio().getNombre(),
                d.getCantidad(), d.getCantidadDevuelta(), d.getSubtotal(), d.getCostoUnitario(),
                p == null ? null : p.getPrecioCompra(), v == null ? null : v.getFactorConversion(), p == null ? null : p.getId(),
                p == null ? null : p.getCategoria().getNombre());
    }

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
