package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.OrdenCompra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** compraId: la compra con la que llegó. Solo viene al pedir una orden, no en el listado. */
public record OrdenCompraDTO(Long id, Long proveedorId, String proveedor, String ruc, LocalDate fecha, OrdenCompra.Estado estado, String nota,
                             List<Linea> detalles, Long compraId) {

    public record Linea(Long varianteId, String producto, String presentacion, BigDecimal cantidad, BigDecimal cantidadConfirmada) {}

    public static OrdenCompraDTO de(OrdenCompra o, Long compraId) {
        return new OrdenCompraDTO(o.getId(), o.getProveedor().getId(), o.getProveedor().getNombreEmpresa(), o.getProveedor().getRuc(), o.getFecha(), o.getEstado(),
                o.getNota(), o.getDetalles().stream().map(d -> new Linea(d.getVariante().getId(), d.getVariante().getProducto().getNombre(),
                d.getVariante().getNombreVariante(), d.getCantidad(), d.getCantidadConfirmada())).toList(), compraId);
    }
}
