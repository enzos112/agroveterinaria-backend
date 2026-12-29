package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.DetalleOrden;
import com.agroveterinaria.gestion.model.OrdenCompra;
import com.agroveterinaria.gestion.model.PagoProveedor;
import com.agroveterinaria.gestion.service.Monto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** fechaConfirmacion: null si todavía es una cotización. total: null mientras no tenga precios. compraId: la compra con la que llegó. Solo viene al pedir una orden, no en el listado. */
public record OrdenCompraDTO(Long id, Long proveedorId, String proveedor, String ruc, LocalDate fecha, LocalDate fechaConfirmacion, OrdenCompra.Estado estado, String nota,
                             List<Linea> detalles, BigDecimal total, Long compraId, Pago pago) {

    /** Lo que se pagó por adelantado. */
    public record Pago(BigDecimal monto, LocalDateTime fecha, PagoProveedor.MetodoPagoProveedor metodoPago) {}

    public record Linea(Long varianteId, String producto, String presentacion, BigDecimal cantidad, BigDecimal cantidadConfirmada, BigDecimal costoUnitario, BigDecimal subtotal) {}

    /** Se suma sin redondear y se redondea una vez, como en la compra. */
    private static BigDecimal total(List<DetalleOrden> detalles) {
        return detalles.stream().filter(d -> d.getCostoUnitario() != null).map(d -> d.getCantidadConfirmada().multiply(d.getCostoUnitario()))
                .reduce(BigDecimal::add).map(Monto::redondear).orElse(null);
    }

    public static OrdenCompraDTO de(OrdenCompra o, Long compraId) {
        return new OrdenCompraDTO(o.getId(), o.getProveedor().getId(), o.getProveedor().getNombreEmpresa(), o.getProveedor().getRuc(), o.getFecha(), o.getFechaConfirmacion(), o.getEstado(),
                o.getNota(), o.getDetalles().stream().map(d -> new Linea(d.getVariante().getId(), d.getVariante().getProducto().nombreConMedida(),
                d.getVariante().getNombreVariante(), d.getCantidad(), d.getCantidadConfirmada(),
                d.getCostoUnitario(), total(List.of(d)))).toList(), total(o.getDetalles()), compraId,
                o.getMontoPagado() == null ? null : new Pago(o.getMontoPagado(), o.getFechaPago(), o.getMetodoPago()));
    }
}
