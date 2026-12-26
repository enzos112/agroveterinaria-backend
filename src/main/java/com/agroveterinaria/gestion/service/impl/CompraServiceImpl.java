package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.RegistrarCompraDTO;
import com.agroveterinaria.gestion.dto.request.DetalleCompraRequest;
import com.agroveterinaria.gestion.dto.response.DeudaProveedorDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.CompraService;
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
    private final ProductoRepository productoRepository;
    private final LoteProductoRepository loteRepository;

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
            BigDecimal cantidadBaseAIncrementar = cantidadVariantes.multiply(factor);

            productoPadre.setStock(productoPadre.getStock().add(cantidadBaseAIncrementar));

            if (factor.compareTo(BigDecimal.ZERO) > 0 && detalleDto.getCantidad().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal nuevoCostoBase = detalleDto.getCostoUnitario().divide(factor, 2, RoundingMode.HALF_UP);
                productoPadre.setPrecioCompra(nuevoCostoBase);
            }

            productoRepository.save(productoPadre);

            if (detalleDto.getFechaVencimiento() != null) {
                LoteProducto lote = new LoteProducto();
                lote.setVariante(variante);
                lote.setFechaVencimiento(detalleDto.getFechaVencimiento());
                lote.setFechaIngreso(compra.getFechaCompra());
                lote.setStockActual(cantidadVariantes);
                loteRepository.save(lote);
            }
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
}