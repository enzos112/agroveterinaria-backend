package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.reporte.ReporteTablas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Costo promedio de una presentación mes a mes. Un mes sin compras va con promedio null. */
public record PreciosCompraDTO(List<Mes> meses, List<Proveedor> proveedores, ReporteTablas tabla, List<Cambio> cambios) {

    /** Costo y precio de venta desde ese momento. precioVenta null: es de antes de guardar el historial. */
    public record Cambio(LocalDateTime fecha, BigDecimal costo, BigDecimal precioVenta) {}

    public record Mes(LocalDate mes, BigDecimal promedio, Map<Long, BigDecimal> porProveedor) {}

    public record Proveedor(Long id, String nombre) {}
}
