package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.model.Gasto.CategoriaGasto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Lo que muestran por igual la pantalla, el PDF y el Excel. Los márgenes van de 0 a 1. */
public record Reporte(LocalDate desde, LocalDate hasta, Resumen resumen, boolean porMes, List<Periodo> periodos,
                      List<ProductoVendido> productos, List<GastoCategoria> gastosPorCategoria, List<GastoHecho> gastos) {

    public record Resumen(long cantidadVentas, BigDecimal ventas, BigDecimal costo, BigDecimal gananciaBruta, BigDecimal margen,
                          BigDecimal gastos, BigDecimal fletes, BigDecimal gananciaNeta, BigDecimal ventaPromedio,
                          long costosAproximados) {}

    /** fecha: el día, o el primero del mes si el reporte va por meses. */
    public record Periodo(LocalDate fecha, long cantidadVentas, BigDecimal ventas, BigDecimal costo, BigDecimal ganancia) {}

    public record ProductoVendido(String nombre, BigDecimal cantidad, BigDecimal ventas, BigDecimal costo,
                                  BigDecimal ganancia, BigDecimal margen) {}

    public record GastoCategoria(CategoriaGasto categoria, long cantidad, BigDecimal monto) {}

    public record GastoHecho(LocalDateTime fecha, String descripcion, CategoriaGasto categoria, BigDecimal monto) {}
}
