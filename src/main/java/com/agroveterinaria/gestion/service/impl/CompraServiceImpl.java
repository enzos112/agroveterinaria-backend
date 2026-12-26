package com.agroveterinaria.gestion.service.impl;

import java.time.LocalDateTime;
import com.agroveterinaria.gestion.dto.request.PagoCompraRequest;
import com.agroveterinaria.gestion.dto.request.RegistrarCompraDTO;
import com.agroveterinaria.gestion.dto.request.DetalleCompraRequest;
import com.agroveterinaria.gestion.dto.response.DeudaProveedorDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.CompraService;
import com.agroveterinaria.gestion.service.InventarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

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

    @Override
    @Transactional
    public Compra registrarCompra(RegistrarCompraDTO dto) {

        Proveedor proveedor = proveedorRepository.findById(dto.getProveedorId())
                .orElseThrow(() -> new RuntimeException("Proveedor no encontrado"));

        Compra compra = new Compra();
        compra.setProveedor(proveedor);
        compra.setNumeroDocumento(dto.getNumeroDocumento());
        compra.setFechaCompra(dto.getFechaCompra());
        compra.setCostoFlete(dto.getCostoFlete() != null ? dto.getCostoFlete() : BigDecimal.ZERO);
        compra.setMontoPagado(dto.getMontoPagado() != null ? dto.getMontoPagado() : BigDecimal.ZERO);

        if (compra.getMontoPagado().compareTo(BigDecimal.ZERO) > 0) {
            compra.setMetodoPago(dto.getMetodoPago() != null ? dto.getMetodoPago() : Compra.MetodoPago.TRANSFERENCIA);
        } else {
            compra.setMetodoPago(Compra.MetodoPago.CREDITO);
        }

        if (dto.isSaleDeCaja() && compra.getMetodoPago() == Compra.MetodoPago.EFECTIVO) {
            cajaAbierta().pagarProveedor(compra.getMontoPagado().setScale(2, RoundingMode.HALF_UP));
        }

        compra.setEstadoPago(Compra.EstadoPagoCompra.DEUDA);
        compra.setCostoTotalProductos(BigDecimal.ZERO);

        compra = compraRepository.save(compra);
        BigDecimal totalProductos = BigDecimal.ZERO;

        for (DetalleCompraRequest detalleDto : dto.getDetalles()) {
            VarianteProducto variante = varianteRepository.findById(detalleDto.getVarianteId())
                    .orElseThrow(() -> new RuntimeException("Variante no encontrada ID: " + detalleDto.getVarianteId()));

            Producto productoPadre = variante.getProducto();
            BigDecimal subtotal = detalleDto.getCantidad().multiply(detalleDto.getCostoUnitario());
            totalProductos = totalProductos.add(subtotal);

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

        compra.setCostoTotalProductos(totalProductos);
        BigDecimal totalDeudaProveedor = totalProductos;

        if (compra.getMontoPagado().compareTo(totalDeudaProveedor) >= 0) {
            compra.setEstadoPago(Compra.EstadoPagoCompra.PAGADO);
        } else if (compra.getMontoPagado().compareTo(BigDecimal.ZERO) > 0) {
            compra.setEstadoPago(Compra.EstadoPagoCompra.PARCIAL);
        } else {
            compra.setEstadoPago(Compra.EstadoPagoCompra.DEUDA);
        }

        return compraRepository.save(compra);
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

        PagoProveedor pago = new PagoProveedor();
        pago.setCompra(compra);
        pago.setMonto(dto.getMonto());
        pago.setMetodoPago(dto.getMetodoPago());
        pago.setFechaPago(LocalDateTime.now());
        pagoProveedorRepository.save(pago);

        compra.setMontoPagado(compra.getCostoTotalProductos().subtract(deuda).add(dto.getMonto()));
        compra.setEstadoPago(compra.deuda().signum() == 0 ? Compra.EstadoPagoCompra.PAGADO : Compra.EstadoPagoCompra.PARCIAL);
        return compra;
    }

    @Override
    @Transactional
    public Compra anularPago(Long compraId, Long pagoId) {
        PagoProveedor pago = pagoProveedorRepository.findById(pagoId)
                .filter(p -> p.getCompra().getId().equals(compraId))
                .orElseThrow(() -> new IllegalArgumentException("Ese pago no es de esta compra."));
        if (pago.getFechaAnulacion() != null) throw new IllegalArgumentException("Ese pago ya estaba anulado.");

        // El efectivo de una caja ya cerrada se contó al cerrarla: sumarlo a la de hoy la descuadraría
        if (pago.getMetodoPago() == PagoProveedor.MetodoPagoProveedor.EFECTIVO_CAJA) {
            arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                    .filter(caja -> !pago.getFechaPago().isBefore(caja.getFechaApertura()))
                    .ifPresent(caja -> caja.anularPagoProveedor(pago.getMonto()));
        }

        pago.setFechaAnulacion(LocalDateTime.now());
        Compra compra = pago.getCompra();
        compra.setMontoPagado(compra.getMontoPagado().subtract(pago.getMonto()));
        compra.setEstadoPago(compra.getMontoPagado().signum() > 0 ? Compra.EstadoPagoCompra.PARCIAL : Compra.EstadoPagoCompra.DEUDA);
        return compra;
    }

    private ArqueoCaja cajaAbierta() {
        return arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new IllegalArgumentException("La caja está cerrada. Ábrela para pagar con su efectivo."));
    }
}