package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.model.Gasto.CategoriaGasto;
import com.agroveterinaria.gestion.model.LoteProducto;
import com.agroveterinaria.gestion.model.Producto;
import com.agroveterinaria.gestion.model.VarianteProducto;
import com.agroveterinaria.gestion.reporte.LineaVendida;
import com.agroveterinaria.gestion.reporte.Reporte;
import com.agroveterinaria.gestion.reporte.Reporte.*;
import com.agroveterinaria.gestion.repository.CompraRepository;
import com.agroveterinaria.gestion.repository.DetalleVentaRepository;
import com.agroveterinaria.gestion.repository.DetalleVentaRepository.UltimaVenta;
import com.agroveterinaria.gestion.repository.GastoRepository;
import com.agroveterinaria.gestion.repository.LoteProductoRepository;
import com.agroveterinaria.gestion.repository.VarianteProductoRepository;
import com.agroveterinaria.gestion.repository.VentaRepository;
import com.agroveterinaria.gestion.service.InventarioService;
import com.agroveterinaria.gestion.service.ReporteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.agroveterinaria.gestion.reporte.Reporte.*;

@Service
@RequiredArgsConstructor
public class ReporteServiceImpl implements ReporteService {

    /** Con más días que estos, el detalle va por meses. */
    private static final int MAX_DIAS = 62;

    private final DetalleVentaRepository detalleVentaRepository;
    private final GastoRepository gastoRepository;
    private final CompraRepository compraRepository;
    private final VentaRepository ventaRepository;
    private final VarianteProductoRepository varianteRepository;
    private final LoteProductoRepository loteRepository;
    private final InventarioService inventarioService;

    // shortcut: suma en memoria cada línea vendida; pasar las sumas a SQL si un año llega a cientos de miles de líneas
    @Override
    @Transactional(readOnly = true)
    public Reporte generar(LocalDate desde, LocalDate hasta) {
        validarRango(desde, hasta);

        var inicio = desde.atStartOfDay();
        var fin = hasta.plusDays(1).atStartOfDay();
        List<LineaVendida> lineas = detalleVentaRepository.vendidoEntre(inicio, fin);
        List<GastoHecho> gastos = gastoRepository.findByFechaGreaterThanEqualAndFechaLessThanOrderByFecha(inicio, fin).stream()
                .map(g -> new GastoHecho(g.getFecha(), g.getDescripcion(), g.getCategoria() != null ? g.getCategoria() : CategoriaGasto.OTROS,
                        g.getMonto().setScale(2, RoundingMode.HALF_UP)))
                .toList();
        boolean porMes = ChronoUnit.DAYS.between(desde, hasta) >= MAX_DIAS;

        return new Reporte(desde, hasta, resumen(lineas, gastos, compraRepository.sumarFletes(desde, hasta), ventaRepository.sumarDescuentos(inicio, fin)), porMes,
                periodos(lineas, desde, hasta, porMes), productos(lineas), porCategoria(lineas), gastos, menosVendidos(lineas));
    }

    /** Parte del inventario y no de las ventas: lo que no se vendió nada es lo que más interesa. Va por producto, porque un saco abierto se vende por kilos. */
    private List<PocoVendido> menosVendidos(List<LineaVendida> lineas) {
        LocalDate hoy = LocalDate.now();
        List<VarianteProducto> variantes = varianteRepository.catalogo();
        Map<Long, BigDecimal> costos = inventarioService.preciosMinimos(variantes);
        Map<Long, BigDecimal> vendible = loteRepository.todosConStock().stream().filter(l -> !l.vencido(hoy))
                .collect(Collectors.groupingBy(l -> l.getVariante().getId(), Collectors.reducing(BigDecimal.ZERO, LoteProducto::getStockActual, BigDecimal::add)));
        Map<Long, BigDecimal> vendido = lineas.stream().filter(l -> l.productoId() != null)
                .collect(Collectors.groupingBy(LineaVendida::productoId, Collectors.reducing(BigDecimal.ZERO, LineaVendida::subtotal, BigDecimal::add)));
        Map<Long, LocalDateTime> ultimas = detalleVentaRepository.ultimasVentas().stream().collect(Collectors.toMap(UltimaVenta::getProductoId, UltimaVenta::getFecha));

        return variantes.stream().filter(v -> vendible.containsKey(v.getId()))
                .collect(Collectors.groupingBy(VarianteProducto::getProducto, LinkedHashMap::new, Collectors.toList())).entrySet().stream().map(e -> {
                    Producto p = e.getKey();
                    return new PocoVendido(p.nombreConMedida() + (p.getMarca() == null ? "" : " - " + p.getMarca().getNombre()), vendido.getOrDefault(p.getId(), BigDecimal.ZERO),
                            sumar(e.getValue(), v -> vendible.get(v.getId()).multiply(v.getFactorConversion())).stripTrailingZeros(),
                            p.getUnidadMedida() == null ? "" : p.getUnidadMedida().getNombre(),
                            sumar(e.getValue(), v -> vendible.get(v.getId()).multiply(costos.get(v.getId()))).setScale(2, RoundingMode.HALF_UP), ultimas.get(p.getId()));
                }).sorted(Comparator.comparing(PocoVendido::ventas).thenComparing(PocoVendido::valor, Comparator.reverseOrder())).toList();
    }

    static void validarRango(LocalDate desde, LocalDate hasta) {
        if (hasta.isBefore(desde)) throw new IllegalArgumentException("La fecha «Hasta» debe ser igual o posterior a «Desde».");
        if (hasta.isAfter(LocalDate.now())) throw new IllegalArgumentException("Las fechas del reporte no pueden ser futuras.");
        if (desde.plusYears(3).isBefore(hasta)) throw new IllegalArgumentException("Elige un rango de 3 años como máximo.");
    }

    private static Resumen resumen(List<LineaVendida> lineas, List<GastoHecho> gastos, BigDecimal fletes, BigDecimal descuentos) {
        long cantidad = contarVentas(lineas);
        BigDecimal ventas = sumar(lineas, LineaVendida::subtotal);
        BigDecimal costo = sumar(lineas, LineaVendida::costo);
        BigDecimal bruta = ventas.subtract(costo);
        BigDecimal gastado = sumar(gastos, GastoHecho::monto);
        return new Resumen(cantidad, ventas, costo, bruta, margen(bruta, ventas), gastado, fletes,
                bruta.subtract(gastado).subtract(fletes),
                cantidad == 0 ? BigDecimal.ZERO : ventas.divide(BigDecimal.valueOf(cantidad), 2, RoundingMode.HALF_UP),
                lineas.stream().filter(LineaVendida::costoAproximado).count(), descuentos);
    }

    /** Incluye los días o meses sin ventas, para que el gráfico no los esconda. */
    private static List<Periodo> periodos(List<LineaVendida> lineas, LocalDate desde, LocalDate hasta, boolean porMes) {
        Map<LocalDate, List<LineaVendida>> porFecha = lineas.stream().collect(Collectors.groupingBy(l -> {
            LocalDate dia = l.fecha().toLocalDate();
            return porMes ? dia.withDayOfMonth(1) : dia;
        }));
        LocalDate primero = porMes ? desde.withDayOfMonth(1) : desde;
        return Stream.iterate(primero, f -> !f.isAfter(hasta), f -> porMes ? f.plusMonths(1) : f.plusDays(1)).map(fecha -> {
            List<LineaVendida> suyas = porFecha.getOrDefault(fecha, List.of());
            BigDecimal ventas = sumar(suyas, LineaVendida::subtotal), costo = sumar(suyas, LineaVendida::costo);
            return new Periodo(fecha, contarVentas(suyas), ventas, costo, ventas.subtract(costo));
        }).toList();
    }

    /** De mayor a menor venta en soles: kilos y sacos no se pueden comparar por cantidad. */
    private static List<ProductoVendido> productos(List<LineaVendida> lineas) {
        return lineas.stream().collect(Collectors.groupingBy(LineaVendida::nombre)).entrySet().stream().map(e -> {
            BigDecimal ventas = sumar(e.getValue(), LineaVendida::subtotal);
            BigDecimal costo = sumar(e.getValue(), LineaVendida::costo);
            BigDecimal ganancia = ventas.subtract(costo);
            return new ProductoVendido(e.getKey(), sumar(e.getValue(), LineaVendida::cantidad), ventas, costo, ganancia, margen(ganancia, ventas));
        }).sorted(Comparator.comparing(ProductoVendido::ventas).reversed().thenComparing(ProductoVendido::nombre)).toList();
    }

    private static List<VentaCategoria> porCategoria(List<LineaVendida> lineas) {
        return lineas.stream().collect(Collectors.groupingBy(l -> l.servicio() != null ? "SERVICIOS" : l.categoria())).entrySet().stream().map(e -> {
            BigDecimal ventas = sumar(e.getValue(), LineaVendida::subtotal);
            return new VentaCategoria(e.getKey(), ventas, ventas.subtract(sumar(e.getValue(), LineaVendida::costo)));
        }).sorted(Comparator.comparing(VentaCategoria::ventas).reversed()).toList();
    }

    static long contarVentas(List<LineaVendida> lineas) {
        return lineas.stream().map(LineaVendida::ventaId).distinct().count();
    }

    static BigDecimal margen(BigDecimal ganancia, BigDecimal ventas) {
        return ventas.signum() == 0 ? BigDecimal.ZERO : ganancia.divide(ventas, 4, RoundingMode.HALF_UP);
    }

    static <T> BigDecimal sumar(Collection<T> filas, Function<T, BigDecimal> valor) {
        return filas.stream().map(valor).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}
