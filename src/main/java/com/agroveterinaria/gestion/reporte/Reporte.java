package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.model.Gasto.CategoriaGasto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Lo que muestran por igual la pantalla, el PDF y el Excel. Los márgenes van de 0 a 1. */
public record Reporte(LocalDate desde, LocalDate hasta, Resumen resumen, boolean porMes, List<Periodo> periodos,
                      List<ProductoVendido> productos, List<GastoCategoria> gastosPorCategoria, List<GastoHecho> gastos,
                      List<PocoVendido> menosVendidos) {

    /** descuentos: lo que se dejó de cobrar; ya está restado de ventas. */
    public record Resumen(long cantidadVentas, BigDecimal ventas, BigDecimal costo, BigDecimal gananciaBruta, BigDecimal margen,
                          BigDecimal gastos, BigDecimal fletes, BigDecimal gananciaNeta, BigDecimal ventaPromedio,
                          long costosAproximados, BigDecimal descuentos) {}

    /** fecha: el día, o el primero del mes si el reporte va por meses. */
    public record Periodo(LocalDate fecha, long cantidadVentas, BigDecimal ventas, BigDecimal costo, BigDecimal ganancia) {}

    public record ProductoVendido(String nombre, BigDecimal cantidad, BigDecimal ventas, BigDecimal costo,
                                  BigDecimal ganancia, BigDecimal margen) {}

    /** Un producto que queda en la tienda, del que menos se vendió al que más. valor: lo que costó lo que queda. ultimaVenta null: nunca se vendió. */
    public record PocoVendido(String nombre, BigDecimal ventas, BigDecimal stock, String unidad, BigDecimal valor, LocalDateTime ultimaVenta) {}

    public record GastoCategoria(CategoriaGasto categoria, long cantidad, BigDecimal monto) {}

    public record GastoHecho(LocalDateTime fecha, String descripcion, CategoriaGasto categoria, BigDecimal monto) {}
}
