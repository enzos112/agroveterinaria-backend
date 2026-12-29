package com.agroveterinaria.gestion.service.impl;

import java.time.LocalDateTime;
import com.agroveterinaria.gestion.dto.request.PagoCompraRequest;
import com.agroveterinaria.gestion.dto.request.RegistrarCompraDTO;
import com.agroveterinaria.gestion.dto.request.DetalleCompraRequest;
import com.agroveterinaria.gestion.dto.response.CompraRegistradaDTO;
import com.agroveterinaria.gestion.dto.response.CompraPorPagarDTO;
import com.agroveterinaria.gestion.dto.response.DeudaProveedorDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.CompraService;
import com.agroveterinaria.gestion.service.HistorialPrecios;
import com.agroveterinaria.gestion.service.InventarioService;
import com.agroveterinaria.gestion.service.Monto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompraServiceImpl implements CompraService {

    private final CompraRepository compraRepository;
    private final DetalleCompraRepository detalleCompraRepository;
    private final ProveedorRepository proveedorRepository;
    private final VarianteProductoRepository varianteRepository;
    private final InventarioService inventarioService;
    private final PagoProveedorRepository pagoProveedorRepository;
    private final ArqueoCajaRepository arqueoCajaRepository;
    private final OrdenCompraRepository ordenRepository;
    private final HistorialPrecios historialPrecios;

    @Override
    @Transactional
    public CompraRegistradaDTO registrarCompra(RegistrarCompraDTO dto) {

        Proveedor proveedor = proveedorRepository.findById(dto.getProveedorId())
                .orElseThrow(() -> new RuntimeException("Proveedor no encontrado"));

        OrdenCompra orden = dto.getOrdenId() == null ? null : recibir(dto.getOrdenId(), proveedor);
        BigDecimal adelanto = orden == null || orden.getMontoPagado() == null ? BigDecimal.ZERO : orden.getMontoPagado();

        // Se suma sin redondear y se redondea una vez, como en la pantalla
        BigDecimal total = Monto.redondear(dto.getDetalles().stream().map(d -> d.getCantidad().multiply(d.getCostoUnitario()))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal pagado = dto.getMontoPagado() != null ? Monto.redondear(dto.getMontoPagado()) : BigDecimal.ZERO;
        // Si llegó menos de lo que se pagó con la orden, la compra se registra igual y el resto queda a favor
        if (pagado.signum() > 0 && pagado.add(adelanto).compareTo(total) > 0) {
            throw new IllegalArgumentException("El pago de S/ " + pagado + " pasa del total de la mercadería, que es S/ " + total + ". El flete va aparte.");
        }

        Compra compra = new Compra();
        compra.setProveedor(proveedor);
        compra.setOrden(orden);
        compra.setNumeroDocumento(dto.getNumeroDocumento());
        compra.setFechaCompra(dto.getFechaCompra());
        compra.setCostoFlete(dto.getCostoFlete() != null ? dto.getCostoFlete() : BigDecimal.ZERO);

        if (pagado.signum() > 0) {
            compra.setMetodoPago(dto.getMetodoPago() != null ? dto.getMetodoPago() : Compra.MetodoPago.TRANSFERENCIA);
        } else if (adelanto.signum() > 0) {
            compra.setMetodoPago(orden.getMetodoPago() == PagoProveedor.MetodoPagoProveedor.EFECTIVO_CAJA ? Compra.MetodoPago.EFECTIVO : Compra.MetodoPago.TRANSFERENCIA);
        } else {
            compra.setMetodoPago(Compra.MetodoPago.CREDITO);
        }

        if (dto.isSaleDeCaja() && compra.getMetodoPago() == Compra.MetodoPago.EFECTIVO) {
            cajaAbierta().pagarProveedor(pagado);
        }

        if (dto.isFleteDeCaja() && compra.getCostoFlete().signum() > 0) {
            cajaAbierta().pagarProveedor(compra.getCostoFlete());
        }

        compra.setCostoTotalProductos(total);
        compra.setMontoPagado(pagado.add(adelanto));
        compra.setEstadoPago(estado(compra));

        compra = compraRepository.save(compra);
        // Ya salió de la caja cuando se pagó la orden: aquí solo pasa a la compra
        if (adelanto.signum() > 0) anotarPago(compra, adelanto, compra.getOrden().getMetodoPago(), compra.getOrden().getFechaPago());

        for (DetalleCompraRequest detalleDto : dto.getDetalles()) {
            VarianteProducto variante = varianteRepository.findById(detalleDto.getVarianteId())
                    .orElseThrow(() -> new RuntimeException("Variante no encontrada ID: " + detalleDto.getVarianteId()));

            Producto productoPadre = variante.getProducto();
            BigDecimal subtotal = Monto.redondear(detalleDto.getCantidad().multiply(detalleDto.getCostoUnitario()));

            DetalleCompra detalle = new DetalleCompra();
            detalle.setCompra(compra);
            detalle.setVariante(variante);
            detalle.setCantidadComprada(detalleDto.getCantidad());
            detalle.setCantidadBonificacion(detalleDto.getBonificacion());
            detalle.setCostoUnitario(detalleDto.getCostoUnitario());
            detalle.setSubtotal(subtotal);
            detalleCompraRepository.save(detalle);

            BigDecimal cantidadVariantes = detalleDto.getCantidad().add(
                    detalleDto.getBonificacion() != null ? detalleDto.getBonificacion() : BigDecimal.ZERO
            );

            BigDecimal factor = variante.getFactorConversion() != null ? variante.getFactorConversion() : BigDecimal.ONE;

            if (factor.compareTo(BigDecimal.ZERO) > 0 && detalleDto.getCantidad().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal nuevoCostoBase = detalleDto.getCostoUnitario().divide(factor, 2, RoundingMode.HALF_UP);
                // Un mililitro puede costar menos de un céntimo: el producto no admite costo 0
                if (nuevoCostoBase.signum() > 0) productoPadre.setPrecioCompra(nuevoCostoBase);
            }

            inventarioService.ingresar(variante, cantidadVariantes, detalleDto.getFechaVencimiento(), compra.getFechaCompra());
        }

        List<Long> productoIds = varianteRepository.findAllById(dto.getDetalles().stream().map(DetalleCompraRequest::getVarianteId).toList()).stream()
                .map(v -> v.getProducto().getId()).distinct().toList();
        List<VarianteProducto> variantes = varianteRepository.findByProductoIdInOrderById(productoIds);
        cambiarPrecios(variantes, dto.getPrecios());
        List<CompraRegistradaDTO.PrecioBajo> bajos = preciosBajos(variantes, dto.getPrecios());
        historialPrecios.anotar(productoIds, CambioPrecio.Motivo.COMPRA);
        return new CompraRegistradaDTO(compra.getId(), bajos);
    }

    private OrdenCompra recibir(Long ordenId, Proveedor proveedor) {
        OrdenCompra orden = ordenRepository.findById(ordenId).orElseThrow(() -> new RuntimeException("Orden no encontrada"));
        if (orden.getEstado() == OrdenCompra.Estado.RECIBIDA) throw new IllegalArgumentException("La llegada de esa orden ya se registró. Mírala en Compras y deudas.");
        if (orden.getEstado() != OrdenCompra.Estado.CONFIRMADA) throw new IllegalArgumentException("Todavía es una cotización: primero confirma las cantidades y los precios del proveedor.");
        if (!orden.getProveedor().getId().equals(proveedor.getId())) throw new IllegalArgumentException("Esa orden es de otro proveedor.");
        orden.setEstado(OrdenCompra.Estado.RECIBIDA);
        return orden;
    }

    /** Vale para todo lo que hay en la tienda, también para lo comprado antes a otro costo. */
    private static void cambiarPrecios(List<VarianteProducto> variantes, Map<Long, BigDecimal> precios) {
        Map<Long, VarianteProducto> porId = variantes.stream().collect(Collectors.toMap(VarianteProducto::getId, v -> v));
        precios.forEach((id, precio) -> {
            VarianteProducto v = porId.get(id);
            if (v == null) throw new IllegalArgumentException("Solo puedes cambiar el precio de los productos de esta compra.");
            v.setPrecioVentaPublico(precio);
            if (v.getFactorConversion().compareTo(BigDecimal.ONE) == 0) v.getProducto().setPrecioVenta(precio);
        });
    }

    /** Se revisa al final porque otra línea del mismo producto también cambia su costo. */
    private List<CompraRegistradaDTO.PrecioBajo> preciosBajos(List<VarianteProducto> variantes, Map<Long, BigDecimal> precios) {
        Map<Long, BigDecimal> minimos = inventarioService.preciosMinimos(variantes);
        List<CompraRegistradaDTO.PrecioBajo> bajos = variantes.stream()
                .filter(v -> v.getPrecioVentaPublico().compareTo(minimos.get(v.getId())) < 0)
                .map(v -> new CompraRegistradaDTO.PrecioBajo(v.getId(), v.getProducto().nombreConMedida() + " (" + v.getNombreVariante() + ")",
                        v.getPrecioVentaPublico(), minimos.get(v.getId())))
                .toList();
        for (CompraRegistradaDTO.PrecioBajo bajo : bajos) {
            if (precios.containsKey(bajo.varianteId())) {
                throw new IllegalArgumentException(bajo.nombre() + " cuesta S/ " + bajo.costo() + ". No se puede vender a S/ " + bajo.precioVenta() + ".");
            }
        }
        return bajos;
    }

    @Override
    public Page<Compra> listarCompras(Long proveedorId, Compra.EstadoPagoCompra estadoPago, LocalDate fechaInicio, LocalDate fechaFin, Pageable pageable) {
        return compraRepository.buscarConFiltros(proveedorId, estadoPago, fechaInicio, fechaFin, pageable);
    }

    @Override
    public List<DeudaProveedorDTO> obtenerDeudasPorProveedor() {
        return compraRepository.obtenerDeudasPorProveedor();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompraPorPagarDTO> porPagarA(Long proveedorId) {
        return detalleCompraRepository.porPagarA(proveedorId).stream()
                .collect(Collectors.groupingBy(DetalleCompra::getCompra, LinkedHashMap::new, Collectors.toList())).entrySet().stream()
                .map(e -> new CompraPorPagarDTO(e.getKey(), e.getKey().getOrden() == null ? null : e.getKey().getOrden().getId(), e.getValue().stream()
                        .map(d -> new CompraPorPagarDTO.Linea(d.getId(), d.getVariante().getProducto().nombreConMedida(), d.getVariante().getNombreVariante(),
                                d.getCantidadComprada(), d.getCostoUnitario())).toList())).toList();
    }

    @Override
    public List<PagoProveedor> listarPagos(Long compraId) {
        return pagoProveedorRepository.findByCompraId(compraId);
    }

    @Override
    @Transactional
    public Compra pagar(Long compraId, PagoCompraRequest dto) {
        Compra compra = compraRepository.findById(compraId)
                .orElseThrow(() -> new IllegalArgumentException("Esa compra ya no existe."));
        BigDecimal deuda = compra.deuda();
        if (dto.getMonto().compareTo(deuda) > 0) {
            throw new IllegalArgumentException("El pago supera la deuda, que es de S/ " + deuda + ".");
        }
        if (dto.getMetodoPago() == PagoProveedor.MetodoPagoProveedor.EFECTIVO_CAJA) {
            cajaAbierta().pagarProveedor(dto.getMonto());
        }

        anotarPago(compra, dto.getMonto(), dto.getMetodoPago(), LocalDateTime.now());
        compra.setMontoPagado(compra.getCostoTotalProductos().subtract(deuda).add(dto.getMonto()));
        compra.setEstadoPago(estado(compra));
        return compra;
    }

    @Override
    @Transactional
    public void pagarDeudas(Long proveedorId, PagoCompraRequest dto) {
        BigDecimal queda = dto.getMonto();
        for (Compra compra : compraRepository.conDeuda()) {
            if (queda.signum() == 0) break;
            if (!compra.getProveedor().getId().equals(proveedorId)) continue;
            PagoCompraRequest parte = new PagoCompraRequest();
            parte.setMonto(queda.min(compra.deuda()));
            parte.setMetodoPago(dto.getMetodoPago());
            pagar(compra.getId(), parte);
            queda = queda.subtract(parte.getMonto());
        }
        if (queda.signum() > 0) throw new IllegalArgumentException("El pago supera la deuda, que es de S/ " + dto.getMonto().subtract(queda) + ".");
    }

    private void anotarPago(Compra compra, BigDecimal monto, PagoProveedor.MetodoPagoProveedor metodo, LocalDateTime fecha) {
        PagoProveedor pago = new PagoProveedor();
        pago.setCompra(compra);
        pago.setMonto(monto);
        pago.setMetodoPago(metodo);
        pago.setFechaPago(fecha);
        pagoProveedorRepository.save(pago);
    }

    private static Compra.EstadoPagoCompra estado(Compra compra) {
        return compra.deuda().signum() <= 0 ? Compra.EstadoPagoCompra.PAGADO
                : compra.getMontoPagado().signum() > 0 ? Compra.EstadoPagoCompra.PARCIAL : Compra.EstadoPagoCompra.DEUDA;
    }

    @Override
    @Transactional
    public Compra anularPago(Long compraId, Long pagoId) {
        PagoProveedor pago = pagoProveedorRepository.findById(pagoId)
                .filter(p -> p.getCompra().getId().equals(compraId))
                .orElseThrow(() -> new IllegalArgumentException("Ese pago no es de esta compra."));
        if (pago.getFechaAnulacion() != null) throw new IllegalArgumentException("Ese pago ya estaba anulado.");

        if (pago.getMetodoPago() == PagoProveedor.MetodoPagoProveedor.EFECTIVO_CAJA) {
            arqueoCajaRepository.devolverPagoProveedor(pago.getFechaPago(), pago.getMonto());
        }

        pago.setFechaAnulacion(LocalDateTime.now());
        Compra compra = pago.getCompra();
        compra.setMontoPagado(compra.getMontoPagado().subtract(pago.getMonto()));
        compra.setEstadoPago(estado(compra));
        return compra;
    }

    private ArqueoCaja cajaAbierta() {
        return arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new IllegalArgumentException("La caja está cerrada. Ábrela para pagar con su efectivo."));
    }
}