package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.LineaBoletaRequest;
import com.agroveterinaria.gestion.dto.response.CompraDetalleDTO;
import com.agroveterinaria.gestion.dto.response.CompraDetalleDTO.Fila;
import com.agroveterinaria.gestion.dto.response.CompraDetalleDTO.Linea;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.reporte.ReporteTablas;
import com.agroveterinaria.gestion.reporte.ReporteTablas.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.BoletaService;
import com.agroveterinaria.gestion.service.LectorBoleta;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.agroveterinaria.gestion.reporte.ReporteTablas.Formato.*;
import static com.agroveterinaria.gestion.service.impl.ReporteTablasServiceImpl.col;
import static com.agroveterinaria.gestion.service.impl.ReporteTablasServiceImpl.fila;
import static java.math.BigDecimal.ZERO;

@Service
@RequiredArgsConstructor
public class BoletaServiceImpl implements BoletaService {

    static final String COINCIDE = "Coincide", FALTO = "Faltó", DE_MAS = "Llegó de más", SIN_BOLETA = "No está en la boleta", NO_LO_MANDO = "No lo mandó";

    /** Por debajo de esto no se propone nada: mejor que la persona elija a que confirme algo equivocado. */
    private static final double PARECIDO_MINIMO = 0.5;
    /** Los costos se escriben con 1 decimal. */
    private static final BigDecimal MARGEN_PRECIO = new BigDecimal("0.1"), IGV = new BigDecimal("1.18");
    private static final int LARGO_NOMBRE = 190;

    private final CompraRepository compraRepository;
    private final DetalleCompraRepository detalleRepository;
    private final BoletaCompraRepository boletaRepository;
    private final LineaBoletaRepository lineaRepository;
    private final NombreProveedorRepository nombreRepository;
    private final VarianteProductoRepository varianteRepository;

    @Override
    @Transactional(readOnly = true)
    public CompraDetalleDTO ver(Long compraId) {
        return armar(buscar(compraId));
    }

    @Override
    @Transactional
    public CompraDetalleDTO subir(Long compraId, String nombre, byte[] pdf) {
        Compra compra = buscar(compraId);
        if (pdf.length < 5 || !new String(pdf, 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1).equals("%PDF-")) {
            throw new IllegalArgumentException("Ese archivo no es un PDF.");
        }
        List<LectorBoleta.Renglon> renglones = LectorBoleta.leer(pdf);

        BoletaCompra boleta = new BoletaCompra();
        boleta.setCompraId(compraId);
        String limpio = nombre == null || nombre.isBlank() ? "boleta.pdf" : nombre;
        boleta.setNombre(limpio.length() > 200 ? limpio.substring(limpio.length() - 200) : limpio);
        boleta.setFecha(LocalDateTime.now());
        boleta.setContenido(pdf);
        boletaRepository.save(boleta);

        List<VarianteProducto> posibles = new ArrayList<>(detalleRepository.deCompra(compraId).stream().map(DetalleCompra::getVariante).toList());
        if (compra.getOrden() != null) compra.getOrden().getDetalles().forEach(d -> posibles.add(d.getVariante()));
        Map<String, VarianteProducto> conocidos = nombreRepository.findByProveedorId(compra.getProveedor().getId()).stream()
                .collect(Collectors.toMap(NombreProveedor::getTexto, NombreProveedor::getVariante));

        lineaRepository.borrarDeCompra(compraId);
        renglones.forEach(r -> guardar(compra, r.texto(), r.cantidad(), r.precio(),
                Optional.ofNullable(conocidos.get(clave(r.texto()))).orElseGet(() -> masParecida(r.texto(), posibles))));
        compra.setBoletaRevisada(null);
        return armar(compra);
    }

    private static VarianteProducto masParecida(String texto, List<VarianteProducto> posibles) {
        return posibles.stream().max(Comparator.comparingDouble(v -> parecido(texto, v))).filter(v -> parecido(texto, v) >= PARECIDO_MINIMO).orElse(null);
    }

    private static double parecido(String texto, VarianteProducto v) {
        return LectorBoleta.parecido(texto, v.getProducto().nombreConMedida(), Objects.requireNonNullElse(v.getNombreVariante(), ""));
    }

    @Override
    @Transactional
    public CompraDetalleDTO guardarLineas(Long compraId, List<LineaBoletaRequest> lineas) {
        Compra compra = buscar(compraId);
        Map<Long, VarianteProducto> variantes = varianteRepository.findAllById(lineas.stream().map(LineaBoletaRequest::varianteId).filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(VarianteProducto::getId, Function.identity()));
        Map<String, NombreProveedor> conocidos = nombreRepository.findByProveedorId(compra.getProveedor().getId()).stream()
                .collect(Collectors.toMap(NombreProveedor::getTexto, Function.identity()));

        lineaRepository.borrarDeCompra(compraId);
        for (LineaBoletaRequest l : lineas) {
            VarianteProducto variante = l.varianteId() == null ? null : variantes.get(l.varianteId());
            if (l.varianteId() != null && variante == null) throw new RuntimeException("Producto no encontrado");
            guardar(compra, l.texto().trim(), l.cantidad(), l.precio(), variante);
            recordar(compra.getProveedor(), clave(l.texto()), variante, conocidos);
        }
        compra.setBoletaRevisada(LocalDateTime.now());
        return armar(compra);
    }

    private void recordar(Proveedor proveedor, String clave, VarianteProducto variante, Map<String, NombreProveedor> conocidos) {
        if (clave.isEmpty()) return;
        NombreProveedor conocido = conocidos.get(clave);
        if (variante == null) {
            if (conocido != null) nombreRepository.delete(conocidos.remove(clave));
            return;
        }
        if (conocido == null) {
            conocido = new NombreProveedor();
            conocido.setProveedor(proveedor);
            conocido.setTexto(clave);
            conocidos.put(clave, conocido);
        }
        conocido.setVariante(variante);
        nombreRepository.save(conocido);
    }

    private void guardar(Compra compra, String texto, BigDecimal cantidad, BigDecimal precio, VarianteProducto variante) {
        LineaBoleta linea = new LineaBoleta();
        linea.setCompra(compra);
        linea.setTexto(texto);
        linea.setCantidad(cantidad);
        linea.setPrecio(precio);
        linea.setVariante(variante);
        lineaRepository.save(linea);
    }

    private static String clave(String texto) {
        String clave = LectorBoleta.normalizar(texto);
        return clave.length() > LARGO_NOMBRE ? clave.substring(0, LARGO_NOMBRE) : clave;
    }

    @Override
    @Transactional(readOnly = true)
    public BoletaCompra archivo(Long compraId) {
        return boletaRepository.findById(compraId).orElseThrow(() -> new RuntimeException("Boleta no encontrada"));
    }

    private Compra buscar(Long id) {
        return compraRepository.findById(id).orElseThrow(() -> new RuntimeException("Compra no encontrada"));
    }

    // ---------- comparación ----------

    private CompraDetalleDTO armar(Compra compra) {
        List<LineaBoleta> lineas = lineaRepository.deCompra(compra.getId());
        List<DetalleCompra> registrado = detalleRepository.deCompra(compra.getId());
        List<DetalleOrden> pedido = compra.getOrden() == null ? List.of() : compra.getOrden().getDetalles();

        Map<Long, VarianteProducto> variantes = new LinkedHashMap<>();
        registrado.forEach(d -> variantes.put(d.getVariante().getId(), d.getVariante()));
        pedido.forEach(d -> variantes.putIfAbsent(d.getVariante().getId(), d.getVariante()));
        lineas.stream().map(LineaBoleta::getVariante).filter(Objects::nonNull).forEach(v -> variantes.putIfAbsent(v.getId(), v));

        List<Fila> filas = new ArrayList<>();
        variantes.forEach((id, v) -> {
            List<DetalleCompra> suyos = registrado.stream().filter(d -> d.getVariante().getId().equals(id)).toList();
            List<LineaBoleta> enBoleta = lineas.stream().filter(l -> l.getVariante() != null && l.getVariante().getId().equals(id)).toList();
            BigDecimal recibido = sumar(suyos, DetalleCompra::getCantidadComprada), regalo = sumar(suyos, DetalleCompra::getCantidadBonificacion);
            BigDecimal costo = suyos.isEmpty() ? null
                    : sumar(suyos, d -> d.getCantidadComprada().multiply(d.getCostoUnitario())).divide(recibido, 2, RoundingMode.HALF_UP);
            filas.add(comparar(id, v.getProducto().nombreConMedida(), v.getNombreVariante(),
                    pedido.stream().filter(d -> d.getVariante().getId().equals(id)).map(DetalleOrden::esperada).findFirst().orElse(null),
                    enBoleta.isEmpty() ? null : sumar(enBoleta, LineaBoleta::getCantidad), !lineas.isEmpty(), recibido, regalo, costo,
                    enBoleta.stream().map(LineaBoleta::getPrecio).filter(p -> p != null && p.signum() > 0).findFirst().orElse(null)));
        });
        lineas.stream().filter(l -> l.getVariante() == null)
                .forEach(l -> filas.add(comparar(null, l.getTexto(), null, null, l.getCantidad(), true, ZERO, ZERO, null, l.getPrecio())));

        BigDecimal porReclamar = lineas.isEmpty() ? ZERO : filas.stream().filter(f -> FALTO.equals(f.estado()))
                .map(f -> f.diferencia().multiply(f.costo() != null ? f.costo() : Objects.requireNonNullElse(f.precioBoleta(), ZERO)))
                .reduce(ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        var boleta = boletaRepository.findDatosByCompraId(compra.getId());
        return new CompraDetalleDTO(compra, compra.getOrden() == null ? null : compra.getOrden().getId(),
                boleta.map(BoletaCompraRepository.Datos::getNombre).orElse(null), boleta.map(BoletaCompraRepository.Datos::getFecha).orElse(null),
                lineas.stream().map(l -> new Linea(l.getId(), l.getTexto(), l.getCantidad(), l.getPrecio(), l.getVariante() == null ? null : l.getVariante().getId(),
                        l.getVariante() == null ? null : l.getVariante().getProducto().nombreConMedida() + " - " + l.getVariante().getNombreVariante())).toList(),
                filas, porReclamar);
    }

    /** Manda la boleta; mientras no haya, se compara con lo pedido. */
    private static Fila comparar(Long id, String producto, String presentacion, BigDecimal pedido, BigDecimal boleta, boolean hayBoleta,
                                 BigDecimal recibido, BigDecimal regalo, BigDecimal costo, BigDecimal precioBoleta) {
        BigDecimal esperado = hayBoleta ? boleta : pedido, llego = recibido.add(regalo), diferencia = null;
        String estado = null;
        if (esperado == null || esperado.signum() == 0) {
            if (llego.signum() == 0) estado = NO_LO_MANDO;
            else if (hayBoleta) estado = SIN_BOLETA;
            else if (pedido != null) estado = DE_MAS;
            if (DE_MAS.equals(estado)) diferencia = llego;
        } else if (esperado.compareTo(llego) > 0) {
            estado = FALTO;
            diferencia = esperado.subtract(llego);
        } else if (esperado.compareTo(recibido) == 0 || esperado.compareTo(llego) == 0) {
            // La bonificación puede venir en la boleta o no
            estado = COINCIDE;
        } else {
            estado = DE_MAS;
            diferencia = llego.subtract(esperado);
        }
        // Una factura muestra el precio sin IGV
        boolean precioDistinto = costo != null && precioBoleta != null && lejos(precioBoleta, costo) && lejos(precioBoleta.multiply(IGV), costo);
        return new Fila(id, producto, presentacion, pedido, boleta, recibido, regalo, costo, precioBoleta, precioDistinto, estado, diferencia);
    }

    private static boolean lejos(BigDecimal a, BigDecimal b) {
        return a.subtract(b).abs().compareTo(MARGEN_PRECIO) > 0;
    }

    private static <T> BigDecimal sumar(List<T> filas, Function<T, BigDecimal> valor) {
        return filas.stream().map(valor).filter(Objects::nonNull).reduce(ZERO, BigDecimal::add);
    }

    // ---------- documento ----------

    @Override
    @Transactional(readOnly = true)
    public ReporteTablas documento(Long compraId) {
        CompraDetalleDTO d = ver(compraId);
        Compra c = d.compra();
        List<Columna> columnas = List.of(col("Producto", TEXTO), col("Presentación", TEXTO), col("Pedido", CANTIDAD), col("Boleta", CANTIDAD),
                col("Recibido", CANTIDAD), col("Bonificación", CANTIDAD), col("Costo c/u", SOLES), col("Resultado", ESTADO), col("Diferencia", CANTIDAD));
        List<List<Object>> filas = d.comparacion().stream().map(BoletaServiceImpl::enFila).toList();
        List<List<Object>> faltantes = d.comparacion().stream().filter(f -> FALTO.equals(f.estado())).map(BoletaServiceImpl::enFila).toList();
        return new ReporteTablas("compra", "Revisión de compra", c.getFechaCompra(), c.getFechaCompra(), List.of(
                new Tarjeta("Proveedor", c.getProveedor().getNombreEmpresa(), TEXTO, c.getProveedor().getRuc() == null ? "Sin RUC registrado" : "RUC " + c.getProveedor().getRuc()),
                new Tarjeta("Documento", Objects.requireNonNullElse(c.getNumeroDocumento(), "S/N"), TEXTO, d.ordenId() == null ? "Sin orden de compra" : "Orden de compra N.º " + d.ordenId()),
                new Tarjeta("Mercadería recibida", c.getCostoTotalProductos(), SOLES, "Sin contar el flete"),
                new Tarjeta("Por reclamar", d.porReclamar(), SOLES, "Está en la boleta y no llegó")
        ), List.of(
                Seccion.de("Productos por reclamar", "Lo que dice la boleta o la orden y no llegó completo.", "No falta nada.", columnas, faltantes),
                Seccion.de("Todos los productos", "«Recibido» es lo que se contó y registró al llegar.", "La compra no tiene productos.", columnas, filas)
        ), null);
    }

    private static List<Object> enFila(Fila f) {
        return fila(f.producto(), f.presentacion(), f.pedido(), f.boleta(), f.recibido(), f.bonificacion(), f.costo(), f.estado(), f.diferencia());
    }
}
