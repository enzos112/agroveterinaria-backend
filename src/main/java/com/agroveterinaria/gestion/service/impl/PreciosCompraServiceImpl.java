package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.response.PreciosCompraDTO;
import com.agroveterinaria.gestion.dto.response.PreciosCompraDTO.Cambio;
import com.agroveterinaria.gestion.dto.response.PreciosCompraDTO.Mes;
import com.agroveterinaria.gestion.model.CambioPrecio;
import com.agroveterinaria.gestion.model.DetalleCompra;
import com.agroveterinaria.gestion.model.VarianteProducto;
import com.agroveterinaria.gestion.reporte.ReporteTablas;
import com.agroveterinaria.gestion.reporte.ReporteTablas.*;
import com.agroveterinaria.gestion.repository.CambioPrecioRepository;
import com.agroveterinaria.gestion.repository.DetalleCompraRepository;
import com.agroveterinaria.gestion.repository.VarianteProductoRepository;
import com.agroveterinaria.gestion.service.PreciosCompraService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.agroveterinaria.gestion.reporte.ReporteTablas.Formato.*;
import static com.agroveterinaria.gestion.service.impl.ReporteServiceImpl.margen;
import static com.agroveterinaria.gestion.service.impl.ReporteTablasServiceImpl.col;
import static com.agroveterinaria.gestion.service.impl.ReporteTablasServiceImpl.fila;

@Service
@RequiredArgsConstructor
public class PreciosCompraServiceImpl implements PreciosCompraService {

    private static final int MAX_MESES = 36;
    private static final DateTimeFormatter NOMBRE_MES = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.of("es", "PE"));

    private final DetalleCompraRepository detalleRepository;
    private final VarianteProductoRepository varianteRepository;
    private final CambioPrecioRepository cambioRepository;

    @Override
    @Transactional(readOnly = true)
    public PreciosCompraDTO generar(Long varianteId, Long proveedorId, int cuantos) {
        if (cuantos < 1 || cuantos > MAX_MESES) throw new IllegalArgumentException("Elige entre 1 y " + MAX_MESES + " meses.");
        VarianteProducto variante = varianteRepository.findById(varianteId).orElseThrow(() -> new RuntimeException("Producto no encontrado"));
        LocalDate hoy = LocalDate.now(), desde = hoy.withDayOfMonth(1).minusMonths(cuantos - 1L);
        List<DetalleCompra> compras = detalleRepository.costosDe(varianteId, proveedorId, desde);

        Map<LocalDate, List<DetalleCompra>> porMes = compras.stream().collect(Collectors.groupingBy(d -> d.getCompra().getFechaCompra().withDayOfMonth(1)));
        List<Mes> meses = Stream.iterate(desde, m -> m.plusMonths(1)).limit(cuantos).map(m -> {
            List<DetalleCompra> suyas = porMes.getOrDefault(m, List.of());
            Map<Long, BigDecimal> cadaUno = new HashMap<>();
            suyas.stream().collect(Collectors.groupingBy(PreciosCompraServiceImpl::proveedor)).forEach((id, d) -> cadaUno.put(id, promedio(d)));
            return new Mes(m, promedio(suyas), cadaUno);
        }).toList();
        List<PreciosCompraDTO.Proveedor> proveedores = compras.stream().map(d -> d.getCompra().getProveedor()).distinct()
                .map(p -> new PreciosCompraDTO.Proveedor(p.getId(), p.getNombreEmpresa())).sorted(Comparator.comparing(PreciosCompraDTO.Proveedor::nombre)).toList();
        List<CambioPrecio> historial = cambioRepository.findByVarianteIdOrderById(varianteId);
        return new PreciosCompraDTO(meses, proveedores, tablas(variante, desde, hoy, compras, meses, porMes, historial), cambios(varianteId, desde, historial));
    }

    /** Antes de que existiera el historial solo se conoce el costo de cada compra. Incluye el último valor previo a «desde», para que la línea no nazca a medias. */
    private List<Cambio> cambios(Long varianteId, LocalDate desde, List<CambioPrecio> historial) {
        LocalDateTime inicio = desde.atStartOfDay();
        List<Cambio> cambios = new ArrayList<>();
        LocalDate primero = historial.isEmpty() ? LocalDate.now().plusDays(1) : historial.getFirst().getFecha().toLocalDate();
        detalleRepository.costosDe(varianteId, null, desde).stream().filter(d -> d.getCompra().getFechaCompra().isBefore(primero))
                .forEach(d -> cambios.add(new Cambio(d.getCompra().getFechaCompra().atStartOfDay(), d.getCostoUnitario(), null)));
        historial.stream().filter(c -> c.getFecha().isBefore(inicio)).reduce((a, b) -> b).ifPresent(c -> cambios.add(new Cambio(inicio, c.getCosto(), c.getPrecioVenta())));
        historial.stream().filter(c -> !c.getFecha().isBefore(inicio)).forEach(c -> cambios.add(new Cambio(c.getFecha(), c.getCosto(), c.getPrecioVenta())));
        return cambios;
    }

    private static ReporteTablas tablas(VarianteProducto v, LocalDate desde, LocalDate hoy, List<DetalleCompra> compras, List<Mes> meses, Map<LocalDate, List<DetalleCompra>> porMes,
                                        List<CambioPrecio> historial) {
        List<Mes> conCompras = meses.stream().filter(m -> m.promedio() != null).toList();
        List<List<Object>> filasMes = new ArrayList<>();
        BigDecimal anterior = null;
        for (Mes m : conCompras) {
            List<DetalleCompra> suyas = porMes.get(m.mes());
            filasMes.add(fila(NOMBRE_MES.format(m.mes()), m.promedio(), anterior == null ? null : m.promedio().subtract(anterior), cambio(anterior, m.promedio()),
                    menor(suyas), mayor(suyas), cantidad(suyas)));
            anterior = m.promedio();
        }
        Collections.reverse(filasMes);
        List<List<Object>> filasProveedor = compras.stream().collect(Collectors.groupingBy(PreciosCompraServiceImpl::proveedor)).values().stream()
                .sorted(Comparator.comparing(PreciosCompraServiceImpl::promedio))
                .map(d -> fila(d.getFirst().getCompra().getProveedor().getNombreEmpresa(), promedio(d), menor(d), mayor(d), d.getLast().getCostoUnitario(),
                        d.getLast().getCompra().getFechaCompra(), cantidad(d))).toList();
        List<List<Object>> detalle = compras.reversed().stream().map(d -> fila(d.getCompra().getFechaCompra(), d.getCompra().getProveedor().getNombreEmpresa(),
                d.getCompra().getNumeroDocumento(), d.getCantidadComprada(), d.getCostoUnitario())).toList();

        List<List<Object>> filasCambio = new ArrayList<>();
        CambioPrecio previo = null;
        for (CambioPrecio c : historial) {
            if (!c.getFecha().isBefore(desde.atStartOfDay())) {
                filasCambio.add(fila(c.getFecha(), switch (c.getMotivo()) { case INICIAL -> "Primer registro"; case COMPRA -> "Compra"; case EDICION -> "Edición"; },
                        previo == null ? null : previo.getCosto(), c.getCosto(), previo == null ? null : previo.getPrecioVenta(), c.getPrecioVenta(),
                        c.getPrecioVenta().subtract(c.getCosto())));
            }
            previo = c;
        }
        Collections.reverse(filasCambio);

        List<Tarjeta> tarjetas = new ArrayList<>();
        if (conCompras.isEmpty()) {
            tarjetas.add(new Tarjeta("Compras", 0, ENTERO, "No hubo en estos meses"));
            tarjetas.add(new Tarjeta("Meses revisados", meses.size(), ENTERO, "Contando el actual"));
        } else {
            Mes primero = conCompras.getFirst(), ultimo = conCompras.getLast();
            BigDecimal diferencia = ultimo.promedio().subtract(primero.promedio());
            tarjetas.add(new Tarjeta("Costo promedio más reciente", ultimo.promedio(), SOLES, "En " + NOMBRE_MES.format(ultimo.mes())));
            tarjetas.add(new Tarjeta(diferencia.signum() < 0 ? "Bajó" : diferencia.signum() > 0 ? "Subió" : "Sin cambio", diferencia.abs(), SOLES,
                    conCompras.size() == 1 ? "Solo hay compras de un mes" : numero(cambio(primero.promedio(), ultimo.promedio()).abs()) + " desde " + NOMBRE_MES.format(primero.mes())));
            tarjetas.add(new Tarjeta("Proveedor más barato", filasProveedor.getFirst().getFirst(), TEXTO, "Promedio de todo el período"));
        }
        return new ReporteTablas("precios", "Historial de precios: " + v.getProducto().nombreConMedida() + " (" + v.getNombreVariante() + ")", desde, hoy, tarjetas, List.of(
                Seccion.de("Por mes", "El promedio toma en cuenta la cantidad: una compra de 100 pesa más que una de 2.", "No hubo compras en estos meses.",
                        List.of(col("Mes", TEXTO), col("Costo promedio", SOLES), col("Cambio", SOLES), col("Cambio %", PORCENTAJE), col("Más barato", SOLES), col("Más caro", SOLES),
                                col("Cantidad", CANTIDAD)), filasMes),
                Seccion.de("Por proveedor", "Del más barato al más caro.", "No hubo compras en estos meses.",
                        List.of(col("Proveedor", TEXTO), col("Costo promedio", SOLES), col("Más barato", SOLES), col("Más caro", SOLES), col("Último costo", SOLES),
                                col("Última compra", FECHA), col("Cantidad", CANTIDAD)), filasProveedor),
                Seccion.de("Cada compra", "De la más nueva a la más antigua.", "No hubo compras en estos meses.",
                        List.of(col("Fecha", FECHA), col("Proveedor", TEXTO), col("Documento", TEXTO), col("Cantidad", CANTIDAD), col("Costo c/u", SOLES)), detalle),
                Seccion.de("Cambios de precio", "Cada vez que cambió lo que cuesta o a cuánto se vende. El precio nuevo vale también para lo que ya había en la tienda.", "Aún no hay cambios guardados.",
                        List.of(col("Fecha", FECHA_HORA), col("Por qué", TEXTO), col("Costaba", SOLES), col("Cuesta", SOLES), col("Se vendía a", SOLES), col("Se vende a", SOLES),
                                col("Ganas c/u", SOLES)), filasCambio)
        ), "Es lo que pagaste por cada uno, sin flete ni bonificaciones. Los meses sin compras no aparecen.");
    }

    private static String numero(BigDecimal proporcion) {
        return com.agroveterinaria.gestion.reporte.Estilo.porcentaje(proporcion);
    }

    private static BigDecimal cambio(BigDecimal antes, BigDecimal ahora) {
        return antes == null ? null : margen(ahora.subtract(antes), antes);
    }

    private static Long proveedor(DetalleCompra d) {
        return d.getCompra().getProveedor().getId();
    }

    private static BigDecimal cantidad(List<DetalleCompra> compras) {
        return compras.stream().map(DetalleCompra::getCantidadComprada).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal menor(List<DetalleCompra> compras) {
        return compras.stream().map(DetalleCompra::getCostoUnitario).min(Comparator.naturalOrder()).orElseThrow();
    }

    private static BigDecimal mayor(List<DetalleCompra> compras) {
        return compras.stream().map(DetalleCompra::getCostoUnitario).max(Comparator.naturalOrder()).orElseThrow();
    }

    private static BigDecimal promedio(List<DetalleCompra> compras) {
        if (compras.isEmpty()) return null;
        return compras.stream().map(d -> d.getCantidadComprada().multiply(d.getCostoUnitario())).reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(cantidad(compras), 2, RoundingMode.HALF_UP);
    }
}
