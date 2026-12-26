package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.DetalleVentaRequest;
import com.agroveterinaria.gestion.dto.request.PagoVentaRequest;
import com.agroveterinaria.gestion.dto.request.RegistrarVentaDTO;
import com.agroveterinaria.gestion.dto.response.DetalleVentaResponseDTO;
import com.agroveterinaria.gestion.dto.response.PagoVentaResponseDTO;
import com.agroveterinaria.gestion.dto.response.VentaResponseDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.InventarioService;
import com.agroveterinaria.gestion.service.VentaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Service
@RequiredArgsConstructor
public class VentaServiceImpl implements VentaService {

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final PagoVentaRepository pagoVentaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final VarianteProductoRepository varianteRepository;
    private final InventarioService inventarioService;
    private final ServicioRepository servicioRepository;
    private final ArqueoCajaRepository arqueoCajaRepository;

    @Override
    @Transactional
    public VentaResponseDTO registrarVenta(RegistrarVentaDTO dto) {

        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        Usuario vendedor = usuarioRepository.findByNombreUsuario(username)
                .orElseThrow(() -> new RuntimeException("Usuario vendedor no encontrado"));

        ArqueoCaja cajaAbierta = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new IllegalArgumentException("La caja está cerrada. Ábrela para vender."));

        Venta venta = new Venta();
        venta.setUsuario(vendedor);
        venta.setFechaVenta(LocalDateTime.now());
        venta.setTotalVenta(dto.getMontoTotal());
        venta.setMontoDescuentoGlobal(dto.getDescuentoGlobal());

        validarTotal(dto);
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

        for (DetalleVentaRequest item : dto.getDetalles()) {
            DetalleVenta detalle = new DetalleVenta();
            detalle.setVenta(ventaGuardada);
            detalle.setTipoItem(item.getTipoItem());
            detalle.setCantidad(item.getCantidad());
            detalle.setPrecioUnitarioVenta(item.getPrecioUnitarioPactado());
            detalle.setSubtotal(subtotal(item));
            detalle.setTipoPrecioAplicado(item.getTipoPrecio());

            if (item.getTipoItem() == DetalleVenta.TipoItem.PRODUCTO) {
                VarianteProducto variante = varianteRepository.findById(item.getVarianteId())
                        .orElseThrow(() -> new RuntimeException("Producto no encontrado"));
                detalle.setVariante(variante);

                BigDecimal minimo = inventarioService.precioMinimo(variante);
                if (item.getPrecioUnitarioPactado().compareTo(minimo) < 0) {
                    throw new IllegalArgumentException("El precio de " + variante.getProducto().getNombre()
                            + " (" + variante.getNombreVariante() + ") no puede bajar de S/ " + minimo + ".");
                }

                detalleVentaRepository.save(detalle);
                inventarioService.vender(detalle);

            } else {
                Servicio servicio = servicioRepository.findById(item.getServicioId())
                        .orElseThrow(() -> new RuntimeException("Servicio no encontrado"));
                detalle.setServicio(servicio);
                detalleVentaRepository.save(detalle);
            }
        }

        for (PagoVentaRequest p : dto.getPagos()) {
            PagoVenta pago = new PagoVenta();
            pago.setVenta(ventaGuardada);
            pago.setMonto(p.getMonto());
            pago.setMetodoPago(p.getMetodoPago());
            pago.setFechaPago(LocalDateTime.now());
            pagoVentaRepository.save(pago);

            cajaAbierta.cobrar(p.getMetodoPago(), p.getMonto());
        }

        arqueoCajaRepository.save(cajaAbierta);

        VentaResponseDTO response = new VentaResponseDTO();
        response.setId(ventaGuardada.getId());
        response.setTotal(ventaGuardada.getTotalVenta());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VentaResponseDTO> listar(LocalDate fecha, Pageable pageable) {
        Page<Venta> ventas = fecha == null ? ventaRepository.findAll(pageable)
                : ventaRepository.findByFechaVentaBetween(fecha.atStartOfDay(), fecha.atTime(LocalTime.MAX), pageable);
        return ventas.map(this::mapToDTO);
    }

    /** Devuelve los productos a sus lotes, el dinero desde la caja abierta y borra lo que quedaba fiado. */
    @Override
    @Transactional
    public VentaResponseDTO anular(Long id, String motivo) {
        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Esa venta no existe."));
        if (venta.getEstado() == Venta.EstadoVenta.ANULADO) {
            throw new IllegalArgumentException("Esta venta ya estaba anulada.");
        }

        for (DetalleVenta detalle : venta.getDetalles()) {
            if (detalle.getVariante() != null) inventarioService.devolver(detalle);
        }

        BigDecimal pagado = BigDecimal.ZERO;
        if (!venta.getPagos().isEmpty()) {
            ArqueoCaja caja = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                    .orElseThrow(() -> new IllegalArgumentException("La caja está cerrada. Ábrela para devolver el dinero."));
            for (PagoVenta pago : venta.getPagos()) {
                caja.devolver(pago.getMetodoPago(), pago.getMonto());
                pagado = pagado.add(pago.getMonto());
            }
        }

        BigDecimal fiado = venta.getTotalVenta().subtract(pagado);
        if (fiado.signum() > 0) {
            Cliente cliente = venta.getCliente();
            cliente.setDeudaActual(cliente.getDeudaActual().subtract(fiado));
        }

        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        venta.setAnuladaPor(usuarioRepository.findByNombreUsuario(username)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado")));
        venta.setFechaAnulacion(LocalDateTime.now());
        venta.setMotivoAnulacion(motivo.trim());
        venta.setEstado(Venta.EstadoVenta.ANULADO);
        return mapToDTO(venta);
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
        if (venta.getAnuladaPor() != null) dto.setAnuladaPor(venta.getAnuladaPor().getNombreCompleto());
        dto.setFechaAnulacion(venta.getFechaAnulacion());
        dto.setMotivoAnulacion(venta.getMotivoAnulacion());
        return dto;
    }

    private DetalleVentaResponseDTO mapDetalle(DetalleVenta detalle) {
        VarianteProducto variante = detalle.getVariante();
        DetalleVentaResponseDTO dto = new DetalleVentaResponseDTO();
        dto.setNombreItem(variante != null
                ? variante.getProducto().getNombre() + " (" + variante.getNombreVariante() + ")"
                : detalle.getServicio().getNombre());
        dto.setCantidad(detalle.getCantidad());
        dto.setPrecioUnitario(detalle.getPrecioUnitarioVenta());
        dto.setSubtotal(detalle.getSubtotal());
        return dto;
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

    private BigDecimal subtotal(DetalleVentaRequest item) {
        return item.getCantidad().multiply(item.getPrecioUnitarioPactado()).setScale(2, RoundingMode.HALF_UP);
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
