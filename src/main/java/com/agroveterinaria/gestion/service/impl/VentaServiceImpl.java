package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.DetalleVentaRequest;
import com.agroveterinaria.gestion.dto.request.PagoVentaRequest;
import com.agroveterinaria.gestion.dto.request.RegistrarVentaDTO;
import com.agroveterinaria.gestion.dto.response.VentaResponseDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.VentaService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VentaServiceImpl implements VentaService {

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final PagoVentaRepository pagoVentaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final VarianteProductoRepository varianteRepository;
    private final LoteProductoRepository loteRepository;
    private final ServicioRepository servicioRepository;
    private final ArqueoCajaRepository arqueoCajaRepository;
    private final ProductoRepository productoRepository;

    @Override
    @Transactional
    public VentaResponseDTO registrarVenta(RegistrarVentaDTO dto) {

        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        Usuario vendedor = usuarioRepository.findByNombreUsuario(username)
                .orElseThrow(() -> new RuntimeException("Usuario vendedor no encontrado"));

        ArqueoCaja cajaAbierta = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new RuntimeException("¡Atención! Debe abrir caja antes de realizar ventas."));

        Venta venta = new Venta();
        venta.setUsuario(vendedor);
        venta.setFechaVenta(LocalDateTime.now());
        venta.setTotalVenta(dto.getMontoTotal());
        venta.setMontoDescuentoGlobal(dto.getDescuentoGlobal());

        BigDecimal totalPagado = dto.getPagos().stream()
                .map(PagoVentaRequest::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (dto.getClienteId() != null) {
            Cliente cliente = clienteRepository.findById(dto.getClienteId())
                    .orElseThrow(() -> new RuntimeException("Cliente no encontrado"));
            venta.setCliente(cliente);

            if (totalPagado.compareTo(dto.getMontoTotal()) < 0) {
                BigDecimal deudaGenerada = dto.getMontoTotal().subtract(totalPagado);
                cliente.setDeudaActual(cliente.getDeudaActual().add(deudaGenerada));
                clienteRepository.save(cliente);
                venta.setEstado(Venta.EstadoVenta.PENDIENTE_PAGO);
            } else {
                venta.setEstado(Venta.EstadoVenta.PAGADO);
            }
        } else {
            if (totalPagado.compareTo(dto.getMontoTotal()) < 0) {
                throw new RuntimeException("Las ventas al público general deben pagarse en su totalidad");
            }
            venta.setEstado(Venta.EstadoVenta.PAGADO);
        }

        Venta ventaGuardada = ventaRepository.save(venta);

        for (DetalleVentaRequest item : dto.getDetalles()) {
            DetalleVenta detalle = new DetalleVenta();
            detalle.setVenta(ventaGuardada);
            detalle.setTipoItem(item.getTipoItem());
            detalle.setCantidad(item.getCantidad());
            detalle.setPrecioUnitarioVenta(item.getPrecioUnitarioPactado());
            detalle.setSubtotal(item.getCantidad().multiply(item.getPrecioUnitarioPactado()));
            detalle.setTipoPrecioAplicado(item.getTipoPrecio());

            if (item.getTipoItem() == DetalleVenta.TipoItem.PRODUCTO) {
                VarianteProducto variante = varianteRepository.findById(item.getVarianteId())
                        .orElseThrow(() -> new RuntimeException("Producto no encontrado"));
                detalle.setVariante(variante);

                descontarStock(variante, item.getCantidad());

            } else {
                Servicio servicio = servicioRepository.findById(item.getServicioId())
                        .orElseThrow(() -> new RuntimeException("Servicio no encontrado"));
                detalle.setServicio(servicio);
            }

            detalleVentaRepository.save(detalle);
        }

        for (PagoVentaRequest p : dto.getPagos()) {
            PagoVenta pago = new PagoVenta();
            pago.setVenta(ventaGuardada);
            pago.setMonto(p.getMonto());
            pago.setMetodoPago(p.getMetodoPago());
            pago.setFechaPago(LocalDateTime.now());
            pagoVentaRepository.save(pago);

            if (p.getMetodoPago().name().equals("EFECTIVO")) {
                BigDecimal nuevoSaldo = cajaAbierta.getSaldoEsperadoEfectivo().add(p.getMonto());
                cajaAbierta.setSaldoEsperadoEfectivo(nuevoSaldo);
            } else {
                BigDecimal nuevoSaldoDig = cajaAbierta.getSaldoEsperadoDigital().add(p.getMonto());
                cajaAbierta.setSaldoEsperadoDigital(nuevoSaldoDig);
            }
        }

        arqueoCajaRepository.save(cajaAbierta);

        VentaResponseDTO response = new VentaResponseDTO();
        response.setId(ventaGuardada.getId());
        response.setTotal(ventaGuardada.getTotalVenta());
        return response;
    }

    private void descontarStock(VarianteProducto variante, BigDecimal cantidadRequerida) {
        BigDecimal pendiente = cantidadRequerida;
        Producto productoPadre = variante.getProducto();

        List<LoteProducto> lotes = loteRepository.findByVarianteIdOrderByFechaVencimientoAsc(variante.getId());

        for (LoteProducto lote : lotes) {
            if (pendiente.compareTo(BigDecimal.ZERO) <= 0) break;

            if (lote.getStockActual().compareTo(BigDecimal.ZERO) > 0) {
                if (lote.getStockActual().compareTo(pendiente) >= 0) {
                    lote.setStockActual(lote.getStockActual().subtract(pendiente));
                    pendiente = BigDecimal.ZERO;
                } else {
                    pendiente = pendiente.subtract(lote.getStockActual());
                    lote.setStockActual(BigDecimal.ZERO);
                }
                loteRepository.save(lote);
            }
        }

        if (pendiente.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal granelActual = productoPadre.getStockGranel() != null
                    ? BigDecimal.valueOf(productoPadre.getStockGranel())
                    : BigDecimal.ZERO;

            if (granelActual.compareTo(pendiente) >= 0) {
                productoPadre.setStockGranel(granelActual.subtract(pendiente).doubleValue());
                pendiente = BigDecimal.ZERO;
            }
        }

        if (pendiente.compareTo(BigDecimal.ZERO) > 0) {
            throw new RuntimeException("Stock insuficiente para " + variante.getNombreVariante() + ". Faltan: " + pendiente + " unidades.");
        }

        BigDecimal stockTotalAnterior = productoPadre.getStock() != null
                ? productoPadre.getStock()
                : BigDecimal.ZERO;

        productoPadre.setStock(stockTotalAnterior.subtract(cantidadRequerida));

        productoRepository.save(productoPadre);
    }
}