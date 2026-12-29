package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.reporte.Estilo;
import com.agroveterinaria.gestion.reporte.LineaVendida;
import com.agroveterinaria.gestion.reporte.ReporteTablas;
import com.agroveterinaria.gestion.reporte.ReporteTablas.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.InventarioService;
import com.agroveterinaria.gestion.service.ReporteTablasService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.agroveterinaria.gestion.reporte.ReporteTablas.ANULADA;
import static com.agroveterinaria.gestion.reporte.ReporteTablas.Formato.*;
import static com.agroveterinaria.gestion.service.impl.ReporteServiceImpl.*;
import static java.math.BigDecimal.ZERO;
import static java.time.temporal.ChronoUnit.DAYS;

// shortcut: arma las filas en memoria; paginar si un reporte llega a cientos de miles
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReporteTablasServiceImpl implements ReporteTablasService {

    private static final int DIAS_AVISO = 30;
    private static final BigDecimal CERCA_DEL_LIMITE = new BigDecimal("0.8");

    private final InventarioService inventarioService;
    private final VarianteProductoRepository varianteRepository;
    private final LoteProductoRepository loteRepository;
    private final DetalleCompraRepository detalleCompraRepository;
    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final PagoVentaRepository pagoVentaRepository;
    private final DevolucionRepository devolucionRepository;
    private final AjusteStockRepository ajusteRepository;
    private final CompraRepository compraRepository;
    private final PagoProveedorRepository pagoProveedorRepository;
    private final OrdenCompraRepository ordenRepository;
    private final ArqueoCajaRepository arqueoCajaRepository;
    private final GastoRepository gastoRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final ServicioRepository servicioRepository;

    @Override
    public ReporteTablas generar(String tipo, LocalDate desde, LocalDate hasta) {
        switch (tipo) {
            case "inventario": return inventario();
            case "stock": return stock();
            case "clientes": return clientes();
            case "ventas", "descuentos", "ajustes", "compras", "caja": break;
            default: throw new IllegalArgumentException("Ese reporte no existe.");
        }
        if (desde == null || hasta == null) throw new IllegalArgumentException("Elige las fechas «Desde» y «Hasta».");
        validarRango(desde, hasta);
        return switch (tipo) {
            case "ventas" -> ventas(desde, hasta);
            case "descuentos" -> descuentos(desde, hasta);
            case "ajustes" -> ajustes(desde, hasta);
            case "compras" -> compras(desde, hasta);
            default -> caja(desde, hasta);
        };
    }

    // ---------- inventario ----------

    private ReporteTablas inventario() {
        LocalDate hoy = LocalDate.now();
        List<VarianteProducto> catalogo = varianteRepository.catalogo();
        List<LoteProducto> lotes = loteRepository.todosConStock();
        Map<Long, BigDecimal> costos = inventarioService.preciosMinimos(catalogo);
        Map<Long, BigDecimal> vendible = lotes.stream().filter(l -> !l.vencido(hoy))
                .collect(Collectors.groupingBy(l -> l.getVariante().getId(), Collectors.reducing(ZERO, LoteProducto::getStockActual, BigDecimal::add)));
        Map<Long, BigDecimal> vendibleAlCosto = alCosto(lotes, costos, hoy);
        // El catálogo ya viene ordenado por producto
        Map<Long, List<VarianteProducto>> porProducto = catalogo.stream()
                .collect(Collectors.groupingBy(v -> v.getProducto().getId(), LinkedHashMap::new, Collectors.toList()));

        List<List<Object>> stock = new ArrayList<>(), reponer = new ArrayList<>();
        BigDecimal valorCosto = ZERO, valorVenta = ZERO;
        int conStock = 0, agotados = 0;
        for (List<VarianteProducto> presentaciones : porProducto.values()) {
            Producto p = presentaciones.getFirst().getProducto();
            BigDecimal minimoProducto = BigDecimal.valueOf(p.getStockMinimo() == null ? 5 : p.getStockMinimo()), enUnidadBase = ZERO;
            for (VarianteProducto v : presentaciones) {
                BigDecimal hay = vendible.getOrDefault(v.getId(), ZERO), costo = costos.get(v.getId()), precio = v.getPrecioVentaPublico();
                BigDecimal minimo = minimo(v, presentaciones);
                BigDecimal alCosto = vendibleAlCosto.getOrDefault(v.getId(), ZERO), aLaVenta = valor(hay, precio);
                valorCosto = valorCosto.add(alCosto);
                valorVenta = valorVenta.add(aLaVenta);
                if (hay.signum() > 0) conStock++;
                enUnidadBase = enUnidadBase.add(hay.multiply(factor(v)));
                stock.add(fila(p.getCodigoBarras(), p.nombreConMedida(), v.getNombreVariante(), p.getCategoria().getNombre(),
                        p.getMarca() == null ? null : p.getMarca().getNombre(), p.getProveedor() == null ? null : p.getProveedor().getNombreEmpresa(),
                        unidad(v.getUnidadMedida()), hay, minimo, estado(hay, minimo),
                        costo, precio, margen(precio.subtract(costo), precio), alCosto, aLaVenta));
            }
            if (enUnidadBase.compareTo(minimoProducto) > 0) continue;
            if (enUnidadBase.signum() <= 0) agotados++;
            BigDecimal falta = minimoProducto.subtract(enUnidadBase);
            reponer.add(fila(p.nombreConMedida(), p.getUnidadMedida() == null ? null : p.getUnidadMedida().getNombre(), enUnidadBase, minimoProducto, falta,
                    p.getProveedor() == null ? null : p.getProveedor().getNombreEmpresa(), p.getProveedor() == null ? null : p.getProveedor().getTelefono(),
                    p.getPrecioCompra(), valor(falta, p.getPrecioCompra())));
        }

        BigDecimal vencido = ZERO;
        int lotesVencidos = 0;
        List<List<Object>> filasLotes = new ArrayList<>();
        for (LoteProducto l : lotes) {
            VarianteProducto v = l.getVariante();
            BigDecimal alCosto = valor(l.getStockActual(), costos.get(v.getId()));
            Long dias = l.getFechaVencimiento() == null ? null : DAYS.between(hoy, l.getFechaVencimiento());
            if (l.vencido(hoy)) {
                vencido = vencido.add(alCosto);
                lotesVencidos++;
            }
            filasLotes.add(fila(v.getProducto().nombreConMedida(), v.getNombreVariante(), l.getNumeroLote(), l.getFechaIngreso(), l.getFechaVencimiento(), dias,
                    l.getStockActual(), alCosto, dias == null ? "No vence" : dias < 0 ? "Vencido" : dias <= DIAS_AVISO ? "Por vencer" : "Vigente"));
        }

        return new ReporteTablas("inventario", "Inventario", null, null, List.of(
                new Tarjeta("Valor al costo", valorCosto, SOLES, contar(conStock, "presentación con stock", "presentaciones con stock")),
                new Tarjeta("Valor a precio de venta", valorVenta, SOLES, "Si vendes todo a precio público"),
                new Tarjeta("Ganancia posible", valorVenta.subtract(valorCosto), SOLES, "Venta menos costo"),
                new Tarjeta("Productos por reponer", reponer.size(), ENTERO, contar(agotados, "agotado", "agotados") + " y " + contar(reponer.size() - agotados, "bajo", "bajos")),
                new Tarjeta("Vencido", vencido, SOLES, contar(lotesVencidos, "lote", "lotes") + ", al costo")
        ), List.of(
                Seccion.de("Stock por presentación", "Lo que puedes vender hoy, sin contar lo vencido.", "No hay productos registrados.",
                        List.of(col("Código", TEXTO), col("Producto", TEXTO), col("Presentación", TEXTO), col("Categoría", TEXTO), col("Marca", TEXTO),
                                col("Proveedor", TEXTO), col("Unidad", TEXTO), col("Stock", CANTIDAD), col("Mínimo", CANTIDAD), col("Estado", ESTADO),
                                col("Costo c/u", SOLES), col("Precio c/u", SOLES), col("Margen", PORCENTAJE), col("Valor al costo", SOLES), col("Valor a la venta", SOLES)),
                        stock, "Valor al costo", "Valor a la venta"),
                Seccion.de("Lotes", "Todo lo que hay, también lo vencido. Primero lo que vence antes.", "No hay lotes con stock.",
                        List.of(col("Producto", TEXTO), col("Presentación", TEXTO), col("N.º de lote", TEXTO), col("Ingreso", FECHA), col("Vence", FECHA),
                                col("Días para vencer", ENTERO), col("Cantidad", CANTIDAD), col("Valor al costo", SOLES), col("Estado", ESTADO)),
                        filasLotes, "Valor al costo"),
                Seccion.de("Por reponer", "Productos en su mínimo o por debajo, contados en su unidad básica.", "No hay productos por reponer.",
                        List.of(col("Producto", TEXTO), col("Presentación", TEXTO), col("Stock", CANTIDAD), col("Mínimo", CANTIDAD), col("Falta", CANTIDAD),
                                col("Proveedor", TEXTO), col("Teléfono", TEXTO), col("Costo c/u", SOLES), col("Costo estimado", SOLES)),
                        reponer, "Costo estimado")
        ), "«Por reponer» usa la misma regla que las pantallas Inventario e Inicio: suma todas las presentaciones del producto (los sacos cerrados también cuentan) "
                + "y la compara con el mínimo que pusiste en «Avisar cuando quede poco». En «Stock por presentación», si el producto tiene varias, cada una se compara "
                + "con su propio mínimo; por eso puede faltar una presentación suelta sin que haga falta comprar. "
                + "«Falta» es lo necesario para llegar al mínimo. El costo es el actual, no el que tenía cada lote cuando entró.");
    }

    /** Suma lo ya redondeado de cada lote, para que coincida con la tabla de lotes. */
    private static Map<Long, BigDecimal> alCosto(List<LoteProducto> lotes, Map<Long, BigDecimal> costos, LocalDate hoy) {
        return lotes.stream().filter(l -> !l.vencido(hoy)).collect(Collectors.groupingBy(l -> l.getVariante().getId(),
                Collectors.reducing(ZERO, l -> valor(l.getStockActual(), costos.get(l.getVariante().getId())), BigDecimal::add)));
    }

    /** El formulario del producto no toca el mínimo de su única presentación: vale el que se escribió ahí. */
    private static BigDecimal minimo(VarianteProducto v, List<VarianteProducto> presentaciones) {
        Integer delProducto = v.getProducto().getStockMinimo();
        return presentaciones.size() == 1 && factor(v).compareTo(BigDecimal.ONE) == 0 ? BigDecimal.valueOf(delProducto == null ? 5 : delProducto) : v.getStockMinimoAlerta();
    }

    private static String estado(BigDecimal hay, BigDecimal minimo) {
        return hay.signum() <= 0 ? "Agotado" : hay.compareTo(minimo) <= 0 ? "Bajo" : "Bien";
    }

    // ---------- stock ----------

    /** «Por pedir» va por producto: suma sus presentaciones y compara con su mínimo. «Todo el inventario» va por presentación, con lo que vale. */
    private ReporteTablas stock() {
        LocalDate hoy = LocalDate.now();
        List<LoteProducto> lotes = loteRepository.todosConStock();
        List<VarianteProducto> catalogo = varianteRepository.catalogo();
        Map<Long, BigDecimal> costos = inventarioService.preciosMinimos(catalogo), valorCompra = alCosto(lotes, costos, hoy);
        Map<Long, BigDecimal> vendible = lotes.stream().filter(l -> !l.vencido(hoy))
                .collect(Collectors.groupingBy(l -> l.getVariante().getId(), Collectors.reducing(ZERO, LoteProducto::getStockActual, BigDecimal::add)));
        Map<Producto, List<VarianteProducto>> porProducto = catalogo.stream()
                .collect(Collectors.groupingBy(VarianteProducto::getProducto, LinkedHashMap::new, Collectors.toList()));

        List<List<Object>> todos = new ArrayList<>(), agotados = new ArrayList<>(), bajos = new ArrayList<>();
        porProducto.forEach((p, presentaciones) -> {
            BigDecimal minimo = BigDecimal.valueOf(p.getStockMinimo() == null ? 5 : p.getStockMinimo());
            BigDecimal hay = presentaciones.stream().map(v -> vendible.getOrDefault(v.getId(), ZERO).multiply(factor(v))).reduce(ZERO, BigDecimal::add);
            boolean agotado = hay.signum() <= 0, bajo = hay.compareTo(minimo) <= 0;
            String estado = estado(hay, minimo), marca = p.getMarca() == null ? null : p.getMarca().getNombre(),
                    unidad = p.getUnidadMedida() == null ? null : p.getUnidadMedida().getNombre(),
                    proveedor = p.getProveedor() == null ? null : p.getProveedor().getNombreEmpresa();
            for (VarianteProducto v : presentaciones) {
                BigDecimal suyo = vendible.getOrDefault(v.getId(), ZERO), suMinimo = minimo(v, presentaciones), costo = costos.get(v.getId()), precio = v.getPrecioVentaPublico();
                todos.add(fila(estado(suyo, suMinimo), p.nombreConMedida(), v.getNombreVariante(), marca, p.getCategoria().getNombre(), suyo, suMinimo, costo, precio,
                        valorCompra.getOrDefault(v.getId(), ZERO), valor(suyo, precio), proveedor));
            }
            if (agotado || bajo) (agotado ? agotados : bajos).add(fila(estado, p.nombreConMedida(), marca, hay, unidad, minimo, minimo.subtract(hay), proveedor,
                    p.getProveedor() == null ? null : p.getProveedor().getTelefono()));
        });
        List<List<Object>> porPedir = new ArrayList<>(agotados);
        porPedir.addAll(bajos);

        return new ReporteTablas("stock", "Inventario completo", null, null, List.of(
                new Tarjeta("Por pedir", porPedir.size(), ENTERO, "De " + contar(porProducto.size(), "producto", "productos")),
                new Tarjeta("Agotados", agotados.size(), ENTERO, "No queda nada"),
                new Tarjeta("Bajos", bajos.size(), ENTERO, "En su mínimo o por debajo"),
                new Tarjeta("Valor a precio de compra", sumar(todos, f -> (BigDecimal) f.get(9)), SOLES, "Lo que te costó lo que hay"),
                new Tarjeta("Valor a precio de venta", sumar(todos, f -> (BigDecimal) f.get(10)), SOLES, "Si vendes todo a precio normal")
        ), List.of(
                Seccion.de("Por pedir", "Primero lo agotado y después lo bajo.", "No hay nada por pedir.",
                        List.of(col("Estado", ESTADO), col("Producto", TEXTO), col("Marca", TEXTO), col("Stock", CANTIDAD), col("Unidad", TEXTO), col("Mínimo", CANTIDAD),
                                col("Falta", CANTIDAD), col("Proveedor", TEXTO), col("Teléfono", TEXTO)), porPedir),
                Seccion.de("Todo el inventario", "Todos los productos con sus precios de hoy y lo que valen. El saco y lo suelto van aparte.", "No hay productos registrados.",
                        List.of(col("Estado", ESTADO), col("Producto", TEXTO), col("Presentación", TEXTO), col("Marca", TEXTO), col("Categoría", TEXTO), col("Stock", CANTIDAD),
                                col("Mínimo", CANTIDAD), col("Precio de compra", SOLES), col("Precio de venta", SOLES), col("Valor de compra", SOLES), col("Valor de venta", SOLES),
                                col("Proveedor", TEXTO)), todos, "Valor de compra", "Valor de venta")
        ), "«Por pedir» suma todas las presentaciones del producto, también los sacos cerrados. Lo vencido no cuenta. «Falta» es lo necesario para llegar al mínimo que pusiste en el producto.");
    }

    // ---------- ventas ----------

    private ReporteTablas ventas(LocalDate desde, LocalDate hasta) {
        LocalDateTime inicio = desde.atStartOfDay(), fin = hasta.plusDays(1).atStartOfDay();
        varianteRepository.catalogo();
        usuarioRepository.findAll();
        servicioRepository.findAll();
        List<Venta> ventas = ventaRepository.entre(inicio, fin);
        List<DetalleVenta> detalles = detalleVentaRepository.deVentasEntre(inicio, fin);
        Map<Long, List<PagoVenta>> pagos = pagoVentaRepository.deVentasEntre(inicio, fin).stream()
                .collect(Collectors.groupingBy(p -> p.getVenta().getId()));

        List<LineaVendida> lineas = new ArrayList<>();
        Map<Usuario, List<LineaVendida>> porVendedor = new LinkedHashMap<>();
        List<List<Object>> productos = new ArrayList<>(), movimientos = new ArrayList<>();
        for (DetalleVenta d : detalles) {
            Venta v = d.getVenta();
            if (d.restante().signum() <= 0) continue;
            LineaVendida l = LineaVendida.de(d);
            String producto = l.servicio() != null ? l.servicio() : l.producto();
            if (v.getEstado() == Venta.EstadoVenta.ANULADO) {
                movimientos.add(fila(v.getFechaAnulacion(), numero(v), "Anulación", l.nombre(), l.cantidad(), l.subtotal(), v.getMotivoAnulacion(), nombre(v.getAnuladaPor())));
                continue;
            }
            lineas.add(l);
            porVendedor.computeIfAbsent(v.getUsuario(), u -> new ArrayList<>()).add(l);
            BigDecimal ganancia = l.subtotal().subtract(l.costo());
            productos.add(fila(l.fecha(), numero(v), nombre(v.getCliente()), nombre(v.getUsuario()), producto, l.presentacion(), l.cantidad(),
                    d.getPrecioUnitarioVenta(), l.subtotal(), l.costo(), ganancia, margen(ganancia, l.subtotal())));
        }
        for (Devolucion d : devolucionRepository.deVentasEntre(inicio, fin)) {
            movimientos.add(fila(d.getFecha(), numero(d.getVenta()), "Devolución", LineaVendida.de(d.getDetalle()).nombre(), d.getCantidad(), d.getMonto(),
                    d.getMotivo(), nombre(d.getUsuario())));
        }
        movimientos.sort(Comparator.comparing(f -> (LocalDateTime) f.getFirst(), Comparator.nullsFirst(Comparator.naturalOrder())));

        List<List<Object>> filasVentas = new ArrayList<>();
        BigDecimal porCobrar = ZERO;
        int conDeuda = 0;
        for (Venta v : ventas) {
            List<PagoVenta> suyos = pagos.getOrDefault(v.getId(), List.of());
            BigDecimal pagado = sumar(suyos, PagoVenta::getMonto);
            boolean anulada = v.getEstado() == Venta.EstadoVenta.ANULADO;
            BigDecimal falta = anulada ? null : v.getTotalVenta().subtract(pagado).max(ZERO);
            if (!anulada && falta.signum() > 0) {
                porCobrar = porCobrar.add(falta);
                conDeuda++;
            }
            filasVentas.add(fila(v.getFechaVenta(), numero(v), nombre(v.getCliente()), nombre(v.getUsuario()), v.getTotalVenta(),
                    pagado(suyos, PagoVenta.MetodoPago.EFECTIVO), pagado(suyos, PagoVenta.MetodoPago.YAPE), pagado(suyos, PagoVenta.MetodoPago.PLIN),
                    pagado(suyos, PagoVenta.MetodoPago.TRANSFERENCIA), pagado, falta,
                    anulada ? ANULADA : v.getEstado() == Venta.EstadoVenta.PENDIENTE_PAGO ? "Por cobrar" : "Pagada"));
        }

        List<List<Object>> vendedores = porVendedor.entrySet().stream().map(e -> {
            BigDecimal vendido = sumar(e.getValue(), LineaVendida::subtotal);
            long cantidad = contarVentas(e.getValue());
            return fila(nombre(e.getKey()), cantidad, vendido, vendido.subtract(sumar(e.getValue(), LineaVendida::costo)),
                    vendido.divide(BigDecimal.valueOf(cantidad), 2, RoundingMode.HALF_UP));
        }).sorted(Comparator.comparing((List<Object> f) -> (BigDecimal) f.get(2)).reversed()).toList();

        BigDecimal vendido = sumar(lineas, LineaVendida::subtotal), ganancia = vendido.subtract(sumar(lineas, LineaVendida::costo));
        long cantidadVentas = contarVentas(lineas);
        return new ReporteTablas("ventas", "Detalle de ventas", desde, hasta, List.of(
                new Tarjeta("Vendido", vendido, SOLES, "Sin lo devuelto ni lo anulado"),
                new Tarjeta("Ganancia", ganancia, SOLES, Estilo.porcentaje(margen(ganancia, vendido)) + " de lo vendido"),
                new Tarjeta("Ventas", cantidadVentas, ENTERO, contar(ventas.size() - cantidadVentas, "anulada aparte", "anuladas aparte")),
                new Tarjeta("Fiado por cobrar", porCobrar, SOLES, contar(conDeuda, "venta por cobrar", "ventas por cobrar")),
                new Tarjeta("Devuelto y anulado", sumar(movimientos, f -> (BigDecimal) f.get(5)), SOLES, contar(movimientos.size(), "producto", "productos"))
        ), List.of(
                Seccion.de("Productos vendidos", "Cada producto de cada venta. La cantidad ya no incluye lo devuelto.", "No hubo ventas en estas fechas.",
                        List.of(col("Fecha y hora", FECHA_HORA), col("N.º venta", TEXTO), col("Cliente", TEXTO), col("Vendedor", TEXTO), col("Producto", TEXTO),
                                col("Presentación", TEXTO), col("Cantidad", CANTIDAD), col("Precio c/u", SOLES), col("Subtotal", SOLES), col("Costo", SOLES),
                                col("Ganancia", SOLES), col("Margen", PORCENTAJE)),
                        productos, "Subtotal", "Costo", "Ganancia"),
                Seccion.de("Ventas", "Cómo se pagó cada venta. Las anuladas aparecen, pero no se suman.", "No hubo ventas en estas fechas.",
                        List.of(col("Fecha y hora", FECHA_HORA), col("N.º venta", TEXTO), col("Cliente", TEXTO), col("Vendedor", TEXTO), col("Total", SOLES),
                                col("Efectivo", SOLES), col("Yape", SOLES), col("Plin", SOLES), col("Transferencia", SOLES), col("Pagado", SOLES),
                                col("Falta cobrar", SOLES), col("Estado", ESTADO)),
                        filasVentas, "Total", "Efectivo", "Yape", "Plin", "Transferencia", "Pagado", "Falta cobrar"),
                Seccion.de("Devoluciones y anulaciones", "De las ventas de estas fechas, aunque se hayan devuelto o anulado después.", "No hubo devoluciones ni anulaciones.",
                        List.of(col("Fecha y hora", FECHA_HORA), col("N.º venta", TEXTO), col("Tipo", TEXTO), col("Producto", TEXTO), col("Cantidad", CANTIDAD),
                                col("Monto", SOLES), col("Motivo", TEXTO), col("Usuario", TEXTO)),
                        movimientos, "Monto"),
                Seccion.de("Por vendedor", "Cuánto vendió cada persona, sin lo devuelto ni lo anulado.", "No hubo ventas en estas fechas.",
                        List.of(col("Vendedor", TEXTO), col("Ventas", ENTERO), col("Vendido", SOLES), col("Ganancia", SOLES), col("Venta promedio", SOLES)),
                        vendedores, "Ventas", "Vendido", "Ganancia")
        ), Estilo.notas(lineas.stream().filter(LineaVendida::costoAproximado).count()));
    }

    /** Vacío si no se usó ese medio, para que resalte el que sí. */
    private static BigDecimal pagado(List<PagoVenta> pagos, PagoVenta.MetodoPago metodo) {
        return pagos.stream().filter(p -> p.getMetodoPago() == metodo).map(PagoVenta::getMonto).reduce(BigDecimal::add).orElse(null);
    }

    // ---------- descuentos ----------

    private ReporteTablas descuentos(LocalDate desde, LocalDate hasta) {
        usuarioRepository.findAll();
        List<Venta> ventas = ventaRepository.entre(desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay()).stream()
                .filter(v -> v.getEstado() != Venta.EstadoVenta.ANULADO).toList();
        List<Venta> rebajadas = ventas.stream().filter(v -> descuento(v).signum() > 0).toList();
        BigDecimal total = sumar(rebajadas, ReporteTablasServiceImpl::descuento), vendido = sumar(ventas, Venta::getTotalVenta);
        Map<LocalDate, List<Venta>> porMes = ventas.stream()
                .collect(Collectors.groupingBy(v -> v.getFechaVenta().toLocalDate().withDayOfMonth(1), TreeMap::new, Collectors.toList()));

        return new ReporteTablas("descuentos", "Descuentos", desde, hasta, List.of(
                new Tarjeta("Dejaste de cobrar", total, SOLES, "Por vender bajo el precio normal"),
                new Tarjeta("Ventas con descuento", rebajadas.size(), ENTERO, "De " + contar(ventas.size(), "venta", "ventas")),
                new Tarjeta("Descuento promedio", rebajadas.isEmpty() ? ZERO : total.divide(BigDecimal.valueOf(rebajadas.size()), 2, RoundingMode.HALF_UP), SOLES,
                        "Por cada venta con descuento"),
                new Tarjeta("Vendido", vendido, SOLES, "Ya con el descuento restado")
        ), List.of(
                Seccion.de("Por mes", "Cuánto dejaste de cobrar cada mes.", "No hubo ventas en estas fechas.",
                        List.of(col("Mes", TEXTO), col("Ventas con descuento", ENTERO), col("A precio normal", SOLES), col("Descuento", SOLES), col("Vendido", SOLES),
                                col("Rebaja", PORCENTAJE)),
                        porMes.entrySet().stream().map(e -> {
                            BigDecimal rebaja = sumar(e.getValue(), ReporteTablasServiceImpl::descuento), cobrado = sumar(e.getValue(), Venta::getTotalVenta);
                            return fila(Estilo.fecha(e.getKey(), true), e.getValue().stream().filter(v -> descuento(v).signum() > 0).count(),
                                    cobrado.add(rebaja), rebaja, cobrado, margen(rebaja, cobrado.add(rebaja)));
                        }).toList(), "Ventas con descuento", "A precio normal", "Descuento", "Vendido"),
                Seccion.de("Por venta", "Solo las ventas en las que bajaste algún precio.", "No hiciste descuentos en estas fechas.",
                        List.of(col("Fecha y hora", FECHA_HORA), col("N.º venta", TEXTO), col("Cliente", TEXTO), col("Vendedor", TEXTO), col("A precio normal", SOLES),
                                col("Descuento", SOLES), col("Vendido", SOLES), col("Rebaja", PORCENTAJE)),
                        rebajadas.stream().map(v -> {
                            BigDecimal normal = v.getTotalVenta().add(descuento(v));
                            return fila(v.getFechaVenta(), numero(v), nombre(v.getCliente()), nombre(v.getUsuario()), normal, descuento(v), v.getTotalVenta(),
                                    margen(descuento(v), normal));
                        }).toList(), "A precio normal", "Descuento", "Vendido")
        ), "El descuento es la diferencia entre el precio normal y el que cobraste. No es un gasto aparte: tu ganancia ya lo tiene restado, porque se calcula con lo que cobraste. "
                + "Incluye lo vencido que vendiste rebajado. No cuentan las ventas anuladas ni lo devuelto. Las ventas anteriores al 27/12/2026 no guardaban el precio normal y salen sin descuento.");
    }

    private static BigDecimal descuento(Venta v) {
        return oCero(v.getMontoDescuentoGlobal());
    }

    // ---------- ajustes ----------

    private ReporteTablas ajustes(LocalDate desde, LocalDate hasta) {
        Map<Long, BigDecimal> costos = inventarioService.preciosMinimos(varianteRepository.catalogo());
        usuarioRepository.findAll();
        List<List<Object>> detalle = new ArrayList<>();
        Map<AjusteStock.Motivo, List<BigDecimal>> porMotivo = new EnumMap<>(AjusteStock.Motivo.class);
        for (AjusteStock a : ajusteRepository.entre(desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay())) {
            LoteProducto l = a.getLote();
            VarianteProducto v = l.getVariante();
            BigDecimal valor = valor(a.getCantidad(), costos.get(v.getId()));
            porMotivo.computeIfAbsent(a.getMotivo(), m -> new ArrayList<>()).add(valor);
            detalle.add(fila(a.getFecha(), v.getProducto().nombreConMedida(), v.getNombreVariante(), l.getNumeroLote(), l.getFechaVencimiento(),
                    motivo(a.getMotivo()), a.getCantidad(), valor, nombre(a.getUsuario())));
        }
        BigDecimal perdido = ZERO;
        for (var m : List.of(AjusteStock.Motivo.MERMA, AjusteStock.Motivo.PERDIDA, AjusteStock.Motivo.VENCIDO)) {
            perdido = perdido.subtract(total(porMotivo.getOrDefault(m, List.of())));
        }
        List<BigDecimal> conteos = porMotivo.getOrDefault(AjusteStock.Motivo.CONTEO, List.of());

        return new ReporteTablas("ajustes", "Ajustes de stock", desde, hasta, List.of(
                new Tarjeta("Perdido", perdido, SOLES, "Merma, pérdida y vencido, al costo"),
                new Tarjeta("Diferencia por conteo", total(conteos), SOLES, contar(conteos.size(), "conteo corregido", "conteos corregidos")),
                new Tarjeta("Ajustes", detalle.size(), ENTERO, "Cambios de stock hechos a mano")
        ), List.of(
                Seccion.de("Por motivo", "Cuánto vale lo que entró y salió, según el motivo.", "No hubo ajustes en estas fechas.",
                        List.of(col("Motivo", TEXTO), col("Ajustes", ENTERO), col("Valor al costo", SOLES)),
                        porMotivo.entrySet().stream().map(e -> fila(motivo(e.getKey()), e.getValue().size(), total(e.getValue()))).toList(), "Ajustes", "Valor al costo"),
                Seccion.de("Detalle", "Positivo si entró, negativo si salió.", "No hubo ajustes en estas fechas.",
                        List.of(col("Fecha y hora", FECHA_HORA), col("Producto", TEXTO), col("Presentación", TEXTO), col("N.º de lote", TEXTO), col("Vence", FECHA),
                                col("Motivo", TEXTO), col("Cantidad", CANTIDAD), col("Valor al costo", SOLES), col("Usuario", TEXTO)),
                        detalle, "Valor al costo")
        ), "El valor se calcula con el costo actual de cada producto, no con el que tenía el día del ajuste. "
                + "Las compras, ventas y devoluciones no aparecen aquí: solo lo que se cambió a mano.");
    }

    private static String motivo(AjusteStock.Motivo motivo) {
        return switch (motivo) {
            case INGRESO -> "Ingreso sin compra";
            case CONTEO -> "Conteo";
            case MERMA -> "Merma";
            case PERDIDA -> "Pérdida";
            case VENCIDO -> "Vencido";
        };
    }

    // ---------- compras ----------

    private ReporteTablas compras(LocalDate desde, LocalDate hasta) {
        varianteRepository.catalogo();
        List<Compra> compras = compraRepository.entre(desde, hasta);
        List<List<Object>> filas = compras.stream().map(c -> fila(c.getFechaCompra(), c.getNumeroDocumento(), c.getProveedor().getNombreEmpresa(),
                c.getCostoTotalProductos(), oCero(c.getCostoFlete()), c.getCostoTotalProductos().add(oCero(c.getCostoFlete())), oCero(c.getMontoPagado()),
                deuda(c), formaDePago(c.getMetodoPago()), switch (c.getEstadoPago()) {
                    case PAGADO -> "Pagado";
                    case PARCIAL -> "Parcial";
                    case DEUDA -> "Deuda";
                })).toList();
        List<List<Object>> productos = detalleCompraRepository.deComprasEntre(desde, hasta).stream().map(d -> fila(d.getCompra().getFechaCompra(),
                d.getCompra().getNumeroDocumento(), d.getCompra().getProveedor().getNombreEmpresa(), d.getVariante().getProducto().nombreConMedida(),
                d.getVariante().getNombreVariante(), d.getCantidadComprada(), d.getCantidadBonificacion(), d.getCostoUnitario(), d.getSubtotal())).toList();
        LocalDateTime inicio = desde.atStartOfDay(), fin = hasta.plusDays(1).atStartOfDay();
        List<List<Object>> pagos = Stream.concat(
                pagoProveedorRepository.vigentesEntre(inicio, fin).stream().map(p -> fila(p.getFechaPago(), p.getCompra().getProveedor().getNombreEmpresa(),
                        p.getCompra().getNumeroDocumento(), origen(p.getMetodoPago()), p.getMonto())),
                ordenRepository.pagadasSinLlegar(inicio, fin).stream().map(o -> fila(o.getFechaPago(), o.getProveedor().getNombreEmpresa(),
                        "Orden N.º " + o.getId() + ", por llegar", origen(o.getMetodoPago()), o.getMontoPagado()))
        ).sorted(Comparator.comparing(f -> (LocalDateTime) f.getFirst())).toList();
        // Vienen de la más antigua a la más nueva
        List<List<Object>> deudas = compraRepository.conDeuda().stream().collect(Collectors.groupingBy(Compra::getProveedor)).entrySet().stream()
                .map(e -> fila(e.getKey().getNombreEmpresa(), e.getKey().getRuc(), e.getKey().getTelefono(), e.getValue().size(),
                        sumar(e.getValue(), ReporteTablasServiceImpl::deuda), e.getValue().getFirst().getFechaCompra()))
                .sorted(Comparator.comparing((List<Object> f) -> (BigDecimal) f.get(4)).reversed()).toList();

        long porPagar = compras.stream().filter(c -> deuda(c).signum() > 0).count();
        return new ReporteTablas("compras", "Compras y deudas", desde, hasta, List.of(
                new Tarjeta("Comprado", sumar(compras, Compra::getCostoTotalProductos), SOLES, contar(compras.size(), "compra, sin flete", "compras, sin fletes")),
                new Tarjeta("Fletes", sumar(compras, c -> oCero(c.getCostoFlete())), SOLES, "Transporte de esas compras"),
                new Tarjeta("Pagado", sumar(compras, c -> oCero(c.getMontoPagado())), SOLES, "De esas compras, hasta hoy"),
                new Tarjeta("Deuda", sumar(compras, ReporteTablasServiceImpl::deuda), SOLES, contar(porPagar, "compra por pagar", "compras por pagar"))
        ), List.of(
                Seccion.de("Compras", "La deuda es solo por la mercadería: el flete no se le debe al proveedor.", "No hubo compras en estas fechas.",
                        List.of(col("Fecha", FECHA), col("Documento", TEXTO), col("Proveedor", TEXTO), col("Mercadería", SOLES), col("Flete", SOLES), col("Total", SOLES),
                                col("Pagado", SOLES), col("Deuda", SOLES), col("Forma de pago", TEXTO), col("Estado", ESTADO)),
                        filas, "Mercadería", "Flete", "Total", "Pagado", "Deuda"),
                Seccion.de("Productos comprados", "La bonificación es lo que el proveedor regaló: entra al stock y no se paga.", "No hubo compras en estas fechas.",
                        List.of(col("Fecha", FECHA), col("Documento", TEXTO), col("Proveedor", TEXTO), col("Producto", TEXTO), col("Presentación", TEXTO),
                                col("Cantidad", CANTIDAD), col("Bonificación", CANTIDAD), col("Costo c/u", SOLES), col("Subtotal", SOLES)),
                        productos, "Subtotal"),
                Seccion.de("Pagos a proveedores", "Pagos hechos en estas fechas, también los adelantos de órdenes que aún no llegan. Lo que se pagó al registrar la compra está en «Compras».",
                        "No hubo pagos en estas fechas.",
                        List.of(col("Fecha y hora", FECHA_HORA), col("Proveedor", TEXTO), col("Documento", TEXTO), col("Origen", TEXTO), col("Monto", SOLES)),
                        pagos, "Monto"),
                Seccion.de("Deuda actual por proveedor", "Todo lo que debes hoy, de cualquier fecha y no solo de las elegidas.", "No debes nada a tus proveedores.",
                        List.of(col("Proveedor", TEXTO), col("RUC", TEXTO), col("Teléfono", TEXTO), col("Compras con deuda", ENTERO), col("Deuda", SOLES),
                                col("Compra más antigua", FECHA)),
                        deudas, "Compras con deuda", "Deuda")
        ), null);
    }

    private static BigDecimal deuda(Compra c) {
        return c.deuda().max(ZERO);
    }

    private static String origen(PagoProveedor.MetodoPagoProveedor metodo) {
        return metodo == PagoProveedor.MetodoPagoProveedor.EFECTIVO_CAJA ? "Efectivo de la caja" : "Yape, banco u otro";
    }

    private static String formaDePago(Compra.MetodoPago metodo) {
        return switch (metodo) {
            case null -> null;
            case EFECTIVO -> "Efectivo";
            case YAPE -> "Yape";
            case PLIN -> "Plin";
            case TRANSFERENCIA -> "Transferencia";
            case DEPOSITO -> "Depósito";
            case CREDITO -> "Crédito";
        };
    }

    // ---------- caja ----------

    private ReporteTablas caja(LocalDate desde, LocalDate hasta) {
        usuarioRepository.findAll();
        List<ArqueoCaja> cajas = arqueoCajaRepository.findByFechaAperturaGreaterThanEqualAndFechaAperturaLessThanOrderByFechaApertura(
                desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay());
        // Una caja puede cerrarse después de «Hasta»: sus gastos se buscan hasta que cerró
        LocalDateTime ahora = LocalDateTime.now().plusSeconds(1);
        LocalDateTime ultima = cajas.stream().map(c -> cierre(c, ahora)).max(Comparator.naturalOrder()).orElse(ahora);
        List<Gasto> gastos = cajas.isEmpty() ? List.of()
                : gastoRepository.findByFechaGreaterThanEqualAndFechaLessThanOrderByFecha(cajas.getFirst().getFechaApertura(), ultima).stream()
                .filter(g -> cajas.stream().anyMatch(c -> esDe(g, c, ahora))).toList();

        List<List<Object>> filas = new ArrayList<>();
        BigDecimal faltantes = ZERO, sobrantes = ZERO;
        int conFalta = 0, conSobra = 0, cerradas = 0;
        for (ArqueoCaja c : cajas) {
            BigDecimal gastado = sumar(gastos.stream().filter(g -> esDe(g, c, ahora)).toList(), ReporteTablasServiceImpl::monto);
            BigDecimal diferencia = oCero(c.getDiferencia()), esperado = oCero(c.getSaldoEsperadoEfectivo());
            if (diferencia.signum() < 0) {
                faltantes = faltantes.subtract(diferencia);
                conFalta++;
            } else if (diferencia.signum() > 0) {
                sobrantes = sobrantes.add(diferencia);
                conSobra++;
            }
            boolean cerrada = c.getEstado() == ArqueoCaja.EstadoCaja.CERRADA;
            if (cerrada) cerradas++;
            filas.add(fila(c.getFechaApertura(), c.getFechaCierre(), cerrada ? "Cerrada" : "Abierta", c.getSaldoInicialEfectivo(),
                    esperado.subtract(c.getSaldoInicialEfectivo()).add(gastado).add(oCero(c.getPagadoProveedores())), gastado, c.getPagadoProveedores(),
                    esperado, c.getSaldoRealEfectivo(), c.getDiferencia(), oCero(c.getSaldoEsperadoDigital()), c.getJustificacionDiferencia()));
        }

        return new ReporteTablas("caja", "Cierres de caja", desde, hasta, List.of(
                new Tarjeta("Cierres", cerradas, ENTERO, cajas.size() > cerradas ? "Hay una caja todavía abierta" : "Cajas abiertas en estas fechas"),
                new Tarjeta("Faltantes", faltantes, SOLES, contar(conFalta, "caja con menos dinero", "cajas con menos dinero")),
                new Tarjeta("Sobrantes", sobrantes, SOLES, contar(conSobra, "caja con más dinero", "cajas con más dinero")),
                new Tarjeta("Cobrado digital", sumar(cajas, c -> oCero(c.getSaldoEsperadoDigital())), SOLES, "Yape, Plin y transferencias")
        ), List.of(
                Seccion.de("Cajas", "Cajas que se abrieron en estas fechas. «Debía haber» es lo inicial más lo cobrado, menos gastos y pagos.", "No se abrió ninguna caja en estas fechas.",
                        List.of(col("Apertura", FECHA_HORA), col("Cierre", FECHA_HORA), col("Estado", ESTADO), col("Inicial", SOLES), col("Cobrado en efectivo", SOLES),
                                col("Gastos", SOLES), col("Pagos a proveedores", SOLES), col("Debía haber", SOLES), col("Contado", SOLES), col("Diferencia", SOLES),
                                col("Digital", SOLES), col("Motivo", TEXTO)),
                        filas, "Cobrado en efectivo", "Gastos", "Pagos a proveedores", "Diferencia", "Digital"),
                Seccion.de("Gastos", "Los que salieron de esas cajas.", "No hubo gastos en esas cajas.",
                        List.of(col("Fecha y hora", FECHA_HORA), col("Descripción", TEXTO), col("Categoría", TEXTO), col("Usuario", TEXTO), col("Monto", SOLES)),
                        gastos.stream().map(g -> fila(g.getFecha(), g.getDescripcion(), Estilo.categoria(g.getCategoria() == null ? Gasto.CategoriaGasto.OTROS : g.getCategoria()),
                                nombre(g.getUsuario()), monto(g))).toList(), "Monto")
        ), "Lo cobrado en efectivo incluye los abonos de clientes y ya descuenta el dinero devuelto. Una diferencia negativa es dinero que faltó; una positiva, que sobró.");
    }

    private static boolean esDe(Gasto g, ArqueoCaja c, LocalDateTime ahora) {
        return !g.getFecha().isBefore(c.getFechaApertura()) && g.getFecha().isBefore(cierre(c, ahora));
    }

    private static LocalDateTime cierre(ArqueoCaja c, LocalDateTime ahora) {
        return c.getFechaCierre() == null ? ahora : c.getFechaCierre();
    }

    private static BigDecimal monto(Gasto g) {
        return g.getMonto().setScale(2, RoundingMode.HALF_UP);
    }

    // ---------- clientes ----------

    private ReporteTablas clientes() {
        LocalDate hoy = LocalDate.now();
        usuarioRepository.findAll();
        List<Cliente> clientes = clienteRepository.findByDeudaActualGreaterThanOrderByDeudaActualDesc(ZERO);
        Map<Long, BigDecimal> pagado = pares(pagoVentaRepository.pagadoDeLoPorCobrar());
        // Ordenadas por cliente y, dentro de cada uno, de la más antigua a la más nueva
        Map<Long, List<Venta>> pendientes = ventaRepository.porCobrar().stream()
                .collect(Collectors.groupingBy(v -> v.getCliente().getId(), LinkedHashMap::new, Collectors.toList()));

        List<List<Object>> filas = new ArrayList<>();
        int sobreLimite = 0;
        for (Cliente c : clientes) {
            BigDecimal debe = c.getDeudaActual(), limite = oCero(c.getLimiteCredito());
            List<Venta> suyas = pendientes.getOrDefault(c.getId(), List.of());
            LocalDate desde = suyas.isEmpty() ? null : suyas.getFirst().getFechaVenta().toLocalDate();
            boolean supera = debe.compareTo(limite) > 0;
            if (supera) sobreLimite++;
            filas.add(fila(c.getNombreCompleto(), c.getTelefono(), limite, debe, limite.subtract(debe).max(ZERO), suyas.size(), desde,
                    desde == null ? null : DAYS.between(desde, hoy),
                    supera ? "Supera el límite" : debe.compareTo(limite.multiply(CERCA_DEL_LIMITE)) >= 0 ? "Cerca del límite" : "Dentro del límite"));
        }
        List<List<Object>> ventas = pendientes.values().stream().flatMap(List::stream).map(v -> {
            BigDecimal yaPagado = pagado.getOrDefault(v.getId(), ZERO);
            return fila(v.getCliente().getNombreCompleto(), v.getFechaVenta().toLocalDate(), numero(v), v.getTotalVenta(), yaPagado,
                    v.getTotalVenta().subtract(yaPagado), DAYS.between(v.getFechaVenta().toLocalDate(), hoy));
        }).toList();
        Optional<List<Object>> masAntigua = ventas.stream().max(Comparator.comparing(f -> (Long) f.getLast()));

        return new ReporteTablas("clientes", "Clientes por cobrar", null, null, List.of(
                new Tarjeta("Por cobrar", sumar(clientes, Cliente::getDeudaActual), SOLES, contar(ventas.size(), "venta por cobrar", "ventas por cobrar")),
                new Tarjeta("Clientes con deuda", clientes.size(), ENTERO, "Deben al menos una venta"),
                new Tarjeta("Sobre su límite", sobreLimite, ENTERO, "Deben más de lo permitido"),
                new Tarjeta("Deuda más antigua", masAntigua.map(List::getLast).orElse(null), ENTERO, masAntigua.map(f -> "días, de " + f.getFirst()).orElse("Nadie debe"))
        ), List.of(
                Seccion.de("Clientes con deuda", "Primero quien más debe.", "Ningún cliente tiene deuda.",
                        List.of(col("Cliente", TEXTO), col("Celular", TEXTO), col("Límite", SOLES), col("Debe", SOLES), col("Disponible", SOLES),
                                col("Ventas por cobrar", ENTERO), col("Desde", FECHA), col("Días", ENTERO), col("Estado", ESTADO)),
                        filas, "Debe", "Ventas por cobrar"),
                Seccion.de("Ventas por cobrar", "Los abonos pagan primero la venta más antigua de cada cliente.", "No hay ventas por cobrar.",
                        List.of(col("Cliente", TEXTO), col("Fecha", FECHA), col("N.º venta", TEXTO), col("Total", SOLES), col("Pagado", SOLES), col("Falta", SOLES), col("Días", ENTERO)),
                        ventas, "Total", "Pagado", "Falta")
        ), null);
    }

    // ---------- piezas ----------

    static Columna col(String titulo, Formato formato) {
        return new Columna(titulo, formato);
    }

    /** List.of no acepta los vacíos. */
    static List<Object> fila(Object... valores) {
        return Arrays.asList(valores);
    }

    private static Map<Long, BigDecimal> pares(List<Object[]> filas) {
        return filas.stream().collect(Collectors.toMap(f -> (Long) f[0], f -> (BigDecimal) f[1]));
    }

    private static BigDecimal valor(BigDecimal cantidad, BigDecimal unitario) {
        return cantidad.multiply(unitario).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal total(List<BigDecimal> valores) {
        return sumar(valores, v -> v);
    }

    private static BigDecimal oCero(BigDecimal valor) {
        return valor == null ? ZERO : valor;
    }

    private static BigDecimal factor(VarianteProducto v) {
        return v.getFactorConversion() == null ? BigDecimal.ONE : v.getFactorConversion();
    }

    /** Texto y no número: nadie quiere ver «1,234» ni sumarlos. */
    private static String numero(Venta v) {
        return v.getId().toString();
    }

    private static String nombre(Usuario u) {
        return u == null ? null : u.getNombreCompleto();
    }

    private static String nombre(Cliente c) {
        return c == null ? null : c.getNombreCompleto();
    }

    private static String contar(long cantidad, String uno, String varios) {
        return cantidad + " " + (cantidad == 1 ? uno : varios);
    }

    private static String unidad(VarianteProducto.UnidadMedida unidad) {
        return switch (unidad) {
            case UNIDAD -> "UND";
            case KG -> "KG";
            case LITRO -> "L";
            case ML -> "ML";
            case METRO -> "M";
            case CAJA -> "CAJA";
        };
    }
}
