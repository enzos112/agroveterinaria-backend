package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.DetalleVentaRequest;
import com.agroveterinaria.gestion.dto.request.DevolverProductoDTO;
import com.agroveterinaria.gestion.dto.request.PagoVentaRequest;
import com.agroveterinaria.gestion.dto.request.RegistrarVentaDTO;
import com.agroveterinaria.gestion.dto.response.DetalleVentaResponseDTO;
import com.agroveterinaria.gestion.dto.response.DevolucionResponseDTO;
import com.agroveterinaria.gestion.dto.response.PagoVentaResponseDTO;
import com.agroveterinaria.gestion.dto.response.VentaResponseDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.InventarioService;
import com.agroveterinaria.gestion.service.Monto;
import com.agroveterinaria.gestion.service.VentaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class VentaServiceImpl implements VentaService {

    private static final Set<VarianteProducto.UnidadMedida> CON_DECIMALES = Set.of(VarianteProducto.UnidadMedida.KG,
            VarianteProducto.UnidadMedida.LITRO, VarianteProducto.UnidadMedida.ML, VarianteProducto.UnidadMedida.METRO);

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final PagoVentaRepository pagoVentaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final VarianteProductoRepository varianteRepository;
    private final LoteProductoRepository loteRepository;
    private final InventarioService inventarioService;
    private final ServicioRepository servicioRepository;
    private final ArqueoCajaRepository arqueoCajaRepository;

    @Override
    @Transactional
    public VentaResponseDTO registrarVenta(RegistrarVentaDTO dto) {

        Usuario vendedor = usuarioActual();
        ArqueoCaja cajaAbierta = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new IllegalArgumentException("La caja está cerrada. Ábrela para vender."));

        Venta venta = new Venta();
        venta.setUsuario(vendedor);
        venta.setFechaVenta(LocalDateTime.now());
        venta.setTotalVenta(dto.getMontoTotal());

        validarTotal(dto);
        dto.getPagos().forEach(p -> p.getMetodoPago().validarCobro());
        BigDecimal totalPagado = dto.getPagos().stream()
                .map(PagoVentaRequest::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal fiado = dto.getMontoTotal().subtract(totalPagado);
        if (fiado.signum() < 0) {
            throw new IllegalArgumentException("Los pagos suman más que el total de la venta.");
        }
        if (dto.getClienteId() != null) {
            venta.setCliente(clienteRepository.findById(dto.getClienteId())
                    .orElseThrow(() -> new RuntimeException("Cliente no encontrado")));
        }
        if (fiado.signum() > 0) fiar(venta.getCliente(), fiado);
        venta.setEstado(fiado.signum() > 0 ? Venta.EstadoVenta.PENDIENTE_PAGO : Venta.EstadoVenta.PAGADO);

        Venta ventaGuardada = ventaRepository.save(venta);

        List<DetalleVenta> detalles = new ArrayList<>();
        for (DetalleVentaRequest item : dto.getDetalles()) {
            DetalleVenta detalle = new DetalleVenta();
            detalle.setVenta(ventaGuardada);
            detalle.setTipoItem(item.getTipoItem());
            detalle.setCantidad(item.getCantidad());
            detalle.setPrecioUnitarioVenta(item.getPrecioUnitarioPactado());
            detalle.setSubtotal(subtotal(item));
            detalle.setTipoPrecioAplicado(item.getTipoPrecio());

            if (item.getTipoItem() == DetalleVenta.TipoItem.PRODUCTO) {
                if (item.getVarianteId() == null) throw new IllegalArgumentException("Falta elegir el producto de una línea de la venta.");
                VarianteProducto variante = varianteRepository.findById(item.getVarianteId())
                        .orElseThrow(() -> new RuntimeException("Producto no encontrado"));
                detalle.setVariante(variante);
                detalle.setVencido(item.isVencido());
                validarFraccion(detalle);

                BigDecimal minimo = inventarioService.precioMinimo(variante);
                if (item.isVencido() && item.getPrecioUnitarioPactado().signum() == 0) {
                    throw new IllegalArgumentException("Escribe a cuánto vendes " + nombre(detalle) + ".");
                }
                // Lo vencido sí se puede rematar por debajo del costo
                if (!item.isVencido() && item.getPrecioUnitarioPactado().compareTo(minimo) < 0) {
                    throw new IllegalArgumentException("El precio de " + variante.getProducto().nombreConMedida()
                            + " (" + variante.getNombreVariante() + ") no puede bajar de S/ " + minimo + ".");
                }
                detalle.setCostoUnitario(minimo);
                detalle.setPrecioLista(variante.getPrecioVentaPublico());

                detalleVentaRepository.save(detalle);
                inventarioService.vender(detalle);

            } else {
                if (item.getServicioId() == null) throw new IllegalArgumentException("Falta elegir el servicio de una línea de la venta.");
                Servicio servicio = servicioRepository.findById(item.getServicioId())
                        .orElseThrow(() -> new RuntimeException("Servicio no encontrado"));
                detalle.setServicio(servicio);
                detalleVentaRepository.save(detalle);
            }
            detalles.add(detalle);
        }

        List<PagoVenta> pagos = new ArrayList<>();
        for (PagoVentaRequest p : dto.getPagos()) {
            pagos.add(pagoVentaRepository.save(pago(ventaGuardada, p.getMetodoPago(), p.getMonto())));
            cajaAbierta.cobrar(p.getMetodoPago(), p.getMonto());
        }

        arqueoCajaRepository.save(cajaAbierta);

        ventaGuardada.setDetalles(detalles);
        ventaGuardada.setMontoDescuentoGlobal(descuento(detalles));
        ventaGuardada.setPagos(pagos);
        ventaGuardada.setDevoluciones(new ArrayList<>());
        return mapToDTO(ventaGuardada);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VentaResponseDTO> listar(LocalDate fecha, Pageable pageable) {
        Page<Venta> ventas = fecha == null ? ventaRepository.findAll(pageable)
                : ventaRepository.findByFechaVentaBetween(fecha.atStartOfDay(), fecha.atTime(LocalTime.MAX), pageable);
        return ventas.map(this::mapToDTO);
    }

    /** Las compras de las que sale la deuda del cliente, de la más antigua a la más nueva. */
    @Override
    @Transactional(readOnly = true)
    public List<VentaResponseDTO> porCobrar(Long clienteId) {
        return ventaRepository.findByClienteIdAndEstadoOrderByIdAsc(clienteId, Venta.EstadoVenta.PENDIENTE_PAGO).stream()
                .map(this::mapToDTO).toList();
    }

    /** Devuelve los productos a sus lotes, el dinero desde la caja abierta y borra lo que quedaba fiado. */
    @Override
    @Transactional
    public VentaResponseDTO anular(Long id, String motivo) {
        Venta venta = buscarVigente(id);
        for (DetalleVenta detalle : venta.getDetalles()) {
            if (detalle.getVariante() != null) inventarioService.devolver(detalle, detalle.restante());
        }
        devolverDinero(venta, venta.getTotalVenta());

        venta.setAnuladaPor(usuarioActual());
        venta.setFechaAnulacion(LocalDateTime.now());
        venta.setMotivoAnulacion(motivo.trim());
        venta.setEstado(Venta.EstadoVenta.ANULADO);
        return mapToDTO(venta);
    }

    /** Baja el total de la venta en lo que valía lo devuelto. Si ya no queda nada, la venta se anula. */
    @Override
    @Transactional
    public VentaResponseDTO devolver(Long id, DevolverProductoDTO dto) {
        Venta venta = buscarVigente(id);
        DetalleVenta detalle = venta.getDetalles().stream().filter(d -> d.getId().equals(dto.getDetalleId())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Ese producto no es de esta venta."));
        if (detalle.getCantidadDevuelta().compareTo(dto.getDevueltaVista()) != 0) {
            throw new IllegalArgumentException("Ya se registró otra devolución de este producto. Vuelve a abrir la venta para revisarla.");
        }
        if (dto.getCantidad().compareTo(detalle.restante()) > 0) {
            throw new IllegalArgumentException("Solo quedan " + detalle.restante().stripTrailingZeros().toPlainString() + " por devolver.");
        }
        // Igual que en pantalla: solo se devuelve una fracción si la venta fue en fracciones
        if (detalle.getVariante() != null && !CON_DECIMALES.contains(detalle.getVariante().getUnidadMedida())
                && !esEntero(dto.getCantidad()) && esEntero(detalle.getCantidad())) {
            throw new IllegalArgumentException(nombre(detalle) + " se devuelve por unidades enteras.");
        }
        BigDecimal quedan = venta.getDetalles().stream().map(DetalleVenta::restante).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (quedan.compareTo(dto.getCantidad()) == 0) return anular(id, dto.getMotivo());

        if (detalle.getVariante() != null) inventarioService.devolver(detalle, dto.getCantidad());
        detalle.setCantidadDevuelta(detalle.getCantidadDevuelta().add(dto.getCantidad()));
        // Se recalcula lo que queda, para que varias devoluciones no acumulen redondeos
        // min: una venta antigua con céntimos podría quedar valiendo más que antes
        BigDecimal subtotal = Monto.redondear(detalle.restante().multiply(detalle.getPrecioUnitarioVenta())).min(detalle.getSubtotal());
        BigDecimal monto = detalle.getSubtotal().subtract(subtotal);
        detalle.setSubtotal(subtotal);
        venta.setMontoDescuentoGlobal(descuento(venta.getDetalles()));

        devolverDinero(venta, monto).forEach((metodo, parte) -> venta.getPagos().add(pago(venta, metodo, parte.negate())));
        venta.setTotalVenta(venta.getTotalVenta().subtract(monto));
        if (pagado(venta).compareTo(venta.getTotalVenta()) == 0) venta.setEstado(Venta.EstadoVenta.PAGADO);

        Devolucion devolucion = new Devolucion();
        devolucion.setVenta(venta);
        devolucion.setDetalle(detalle);
        devolucion.setCantidad(dto.getCantidad());
        devolucion.setMonto(monto);
        devolucion.setMotivo(dto.getMotivo().trim());
        devolucion.setFecha(LocalDateTime.now());
        devolucion.setUsuario(usuarioActual());
        venta.getDevoluciones().add(devolucion);
        return mapToDTO(venta);
    }

    /** Primero baja lo que falta cobrar; el resto sale de la caja por donde entró. Devuelve cuánto salió por cada medio. */
    private Map<PagoVenta.MetodoPago, BigDecimal> devolverDinero(Venta venta, BigDecimal monto) {
        BigDecimal deuda = venta.getTotalVenta().subtract(pagado(venta)).min(monto);
        if (deuda.signum() > 0) {
            Cliente cliente = venta.getCliente();
            cliente.setDeudaActual(cliente.getDeudaActual().subtract(deuda));
        }

        Map<PagoVenta.MetodoPago, BigDecimal> salidas = new EnumMap<>(PagoVenta.MetodoPago.class);
        BigDecimal resto = monto.subtract(deuda);
        if (resto.signum() == 0) return salidas;

        ArqueoCaja caja = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new IllegalArgumentException("La caja está cerrada. Ábrela para devolver el dinero."));
        Map<PagoVenta.MetodoPago, BigDecimal> entradas = new EnumMap<>(PagoVenta.MetodoPago.class);
        venta.getPagos().forEach(p -> entradas.merge(p.getMetodoPago(), p.getMonto(), BigDecimal::add));
        for (var entrada : entradas.entrySet()) {
            BigDecimal parte = entrada.getValue().min(resto);
            if (parte.signum() == 0) continue;
            caja.devolver(entrada.getKey(), parte);
            salidas.put(entrada.getKey(), parte);
            resto = resto.subtract(parte);
        }
        return salidas;
    }

    private static BigDecimal descuento(List<DetalleVenta> detalles) {
        return detalles.stream().map(VentaServiceImpl::descuento).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Lo que se dejó de cobrar frente al precio normal. Vender más caro no es un descuento negativo. */
    private static BigDecimal descuento(DetalleVenta detalle) {
        if (detalle.getPrecioLista() == null) return BigDecimal.ZERO;
        return Monto.redondear(detalle.restante().multiply(detalle.getPrecioLista())).subtract(detalle.getSubtotal()).max(BigDecimal.ZERO);
    }

    private static BigDecimal pagado(Venta venta) {
        return venta.getPagos().stream().map(PagoVenta::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static PagoVenta pago(Venta venta, PagoVenta.MetodoPago metodo, BigDecimal monto) {
        PagoVenta pago = new PagoVenta();
        pago.setVenta(venta);
        pago.setMonto(monto);
        pago.setMetodoPago(metodo);
        pago.setFechaPago(LocalDateTime.now());
        return pago;
    }

    private Venta buscarVigente(Long id) {
        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Esa venta no existe."));
        if (venta.getEstado() == Venta.EstadoVenta.ANULADO) {
            throw new IllegalArgumentException("Esta venta ya estaba anulada.");
        }
        return venta;
    }

    private Usuario usuarioActual() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return usuarioRepository.findByNombreUsuario(username)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
    }

    private VentaResponseDTO mapToDTO(Venta venta) {
        VentaResponseDTO dto = new VentaResponseDTO();
        dto.setId(venta.getId());
        dto.setFecha(venta.getFechaVenta());
        dto.setNombreVendedor(venta.getUsuario().getNombreCompleto());
        if (venta.getCliente() != null) dto.setNombreCliente(venta.getCliente().getNombreCompleto());
        dto.setTotal(venta.getTotalVenta());
        dto.setDescuentoAplicado(venta.getMontoDescuentoGlobal());
        dto.setEstado(venta.getEstado());
        dto.setProductos(venta.getDetalles().stream().map(this::mapDetalle).toList());
        dto.setPagos(venta.getPagos().stream()
                .map(p -> new PagoVentaResponseDTO(p.getFechaPago(), p.getMetodoPago(), p.getMonto())).toList());
        dto.setDevoluciones(venta.getDevoluciones().stream().map(d -> new DevolucionResponseDTO(d.getFecha(), nombre(d.getDetalle()),
                d.getCantidad(), d.getMonto(), d.getMotivo(), d.getUsuario().getNombreCompleto())).toList());
        if (venta.getAnuladaPor() != null) dto.setAnuladaPor(venta.getAnuladaPor().getNombreCompleto());
        dto.setFechaAnulacion(venta.getFechaAnulacion());
        dto.setMotivoAnulacion(venta.getMotivoAnulacion());
        return dto;
    }

    private DetalleVentaResponseDTO mapDetalle(DetalleVenta detalle) {
        DetalleVentaResponseDTO dto = new DetalleVentaResponseDTO();
        dto.setId(detalle.getId());
        dto.setNombreItem(nombre(detalle));
        dto.setDescripcion(descripcion(detalle));
        if (detalle.getVariante() != null) dto.setUnidad(detalle.getVariante().getUnidadMedida());
        dto.setCantidad(detalle.getCantidad());
        dto.setCantidadDevuelta(detalle.getCantidadDevuelta());
        dto.setPrecioUnitario(detalle.getPrecioUnitarioVenta());
        dto.setPrecioLista(detalle.getPrecioLista());
        dto.setDescuento(descuento(detalle));
        dto.setSubtotal(detalle.getSubtotal());
        return dto;
    }

    private static String nombre(DetalleVenta detalle) {
        VarianteProducto variante = detalle.getVariante();
        return variante != null
                ? variante.getProducto().nombreConMedida() + " (" + variante.getNombreVariante() + ")" + (detalle.isVencido() ? " vencido" : "")
                : detalle.getServicio().getNombre();
    }

    /** «SACO» sí se queda, aunque sea la unidad del producto: junto a la cantidad solo diría «und». */
    private static String descripcion(DetalleVenta detalle) {
        VarianteProducto variante = detalle.getVariante();
        if (variante == null || variante.getProducto().getUnidadMedida() == null
                || !variante.getProducto().getUnidadMedida().getNombre().equalsIgnoreCase(variante.getNombreVariante())
                || variante.getUnidadMedida() == VarianteProducto.UnidadMedida.UNIDAD && !variante.getNombreVariante().equalsIgnoreCase("UNIDAD")) return nombre(detalle);
        return variante.getProducto().nombreConMedida() + (detalle.isVencido() ? " vencido" : "");
    }

    /** Sin esto se podría vender bajo el costo mandando un total menor o un descuento. */
    private void validarTotal(RegistrarVentaDTO dto) {
        BigDecimal suma = dto.getDetalles().stream().map(this::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (dto.getDescuentoGlobal() != null && dto.getDescuentoGlobal().signum() > 0) {
            throw new IllegalArgumentException("El descuento se aplica en el precio de cada producto.");
        }
        if (suma.compareTo(dto.getMontoTotal()) != 0) {
            throw new IllegalArgumentException("El total no coincide con los productos: deben ser S/ " + suma + ".");
        }
    }

    /** Igual que en pantalla: con decimales si la unidad lo permite o si lo que queda en esos lotes ya está fraccionado. */
    private void validarFraccion(DetalleVenta detalle) {
        VarianteProducto variante = detalle.getVariante();
        if (esEntero(detalle.getCantidad()) || CON_DECIMALES.contains(variante.getUnidadMedida())) return;
        LocalDate hoy = LocalDate.now();
        BigDecimal stock = loteRepository.conStock(variante.getId()).stream().filter(l -> l.vencido(hoy) == detalle.isVencido())
                .map(LoteProducto::getStockActual).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (esEntero(stock)) throw new IllegalArgumentException(nombre(detalle) + " se vende por unidades enteras.");
    }

    private static boolean esEntero(BigDecimal cantidad) {
        return cantidad.stripTrailingZeros().scale() <= 0;
    }

    private BigDecimal subtotal(DetalleVentaRequest item) {
        return Monto.redondear(item.getCantidad().multiply(item.getPrecioUnitarioPactado()));
    }

    private void fiar(Cliente cliente, BigDecimal monto) {
        if (cliente == null) {
            throw new IllegalArgumentException("Para vender fiado elige al cliente.");
        }
        BigDecimal limite = cliente.getLimiteCredito() != null ? cliente.getLimiteCredito() : BigDecimal.ZERO;
        BigDecimal disponible = limite.subtract(cliente.getDeudaActual()).max(BigDecimal.ZERO);
        if (monto.compareTo(disponible) > 0) {
            throw new IllegalArgumentException("A " + cliente.getNombreCompleto() + " solo se le puede fiar S/ " + disponible + " más.");
        }
        cliente.setDeudaActual(cliente.getDeudaActual().add(monto));
        clienteRepository.save(cliente);
    }
}
