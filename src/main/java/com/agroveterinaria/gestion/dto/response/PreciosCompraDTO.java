package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.reporte.ReporteTablas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Costo promedio de una presentación mes a mes. Un mes sin compras va con promedio null. */
public record PreciosCompraDTO(List<Mes> meses, List<Proveedor> proveedores, ReporteTablas tabla) {

    public record Mes(LocalDate mes, BigDecimal promedio, Map<Long, BigDecimal> porProveedor) {}

    public record Proveedor(Long id, String nombre) {}
}
