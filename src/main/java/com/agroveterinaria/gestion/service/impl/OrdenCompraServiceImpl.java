package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.ConfirmarOrdenRequest;
import com.agroveterinaria.gestion.dto.request.OrdenCompraRequest;
import com.agroveterinaria.gestion.dto.request.PagoOrdenRequest;
import com.agroveterinaria.gestion.dto.response.OrdenCompraDTO;
import com.agroveterinaria.gestion.model.ArqueoCaja;
import com.agroveterinaria.gestion.model.DetalleOrden;
import com.agroveterinaria.gestion.model.OrdenCompra;
import com.agroveterinaria.gestion.model.OrdenCompra.Estado;
import com.agroveterinaria.gestion.model.PagoProveedor;
import com.agroveterinaria.gestion.model.VarianteProducto;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.OrdenCompraService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrdenCompraServiceImpl implements OrdenCompraService {

    private final OrdenCompraRepository ordenRepository;
    private final CompraRepository compraRepository;
    private final ProveedorRepository proveedorRepository;
    private final VarianteProductoRepository varianteRepository;
    private final ArqueoCajaRepository arqueoCajaRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<OrdenCompraDTO> listar(Boolean cotizacion, Estado estado, Pageable pageable) {
        return ordenRepository.listar(cotizacion, estado, pageable).map(o -> OrdenCompraDTO.de(o, null));
    }

    @Override
    @Transactional(readOnly = true)
    public OrdenCompraDTO ver(Long id) {
        return OrdenCompraDTO.de(buscar(id), compraRepository.idPorOrden(id).orElse(null));
    }

    @Override
    @Transactional
    public OrdenCompraDTO crear(OrdenCompraRequest dto) {
        OrdenCompra orden = new OrdenCompra();
        orden.setFecha(LocalDate.now());
        llenar(orden, dto);
        return OrdenCompraDTO.de(ordenRepository.save(orden), null);
    }

    @Override
    @Transactional
    public OrdenCompraDTO modificar(Long id, OrdenCompraRequest dto) {
        OrdenCompra orden = abierta(id);
        // Lo que cambió hay que volver a cotizarlo: los precios de antes ya no valen
        orden.setEstado(Estado.PENDIENTE);
        orden.setFechaConfirmacion(null);
        llenar(orden, dto);
        return OrdenCompraDTO.de(orden, null);
    }

    private void llenar(OrdenCompra orden, OrdenCompraRequest dto) {
        Map<Long, OrdenCompraRequest.Linea> pedido = porVariante(dto.detalles(), OrdenCompraRequest.Linea::varianteId);
        if (pedido.values().stream().map(OrdenCompraRequest.Linea::cantidad).anyMatch(c -> c.signum() == 0)) throw new IllegalArgumentException("Escribe cuánto quieres pedir de cada producto.");
        if (orden.getMontoPagado() != null && !orden.getProveedor().getId().equals(dto.proveedorId())) {
            throw new IllegalArgumentException("Ya le pagaste a " + orden.getProveedor().getNombreEmpresa() + ". Anula ese pago antes de cambiar de proveedor.");
        }
        orden.setProveedor(proveedorRepository.findById(dto.proveedorId()).orElseThrow(() -> new RuntimeException("Proveedor no encontrado")));
        orden.setNota(dto.nota() == null || dto.nota().isBlank() ? null : dto.nota().trim());
        Map<Long, VarianteProducto> variantes = varianteRepository.findAllById(pedido.keySet()).stream()
                .collect(Collectors.toMap(VarianteProducto::getId, Function.identity()));
        orden.getDetalles().clear();
        dto.detalles().forEach(linea -> {
            VarianteProducto variante = variantes.get(linea.varianteId());
            if (variante == null) throw new RuntimeException("Producto no encontrado");
            DetalleOrden detalle = new DetalleOrden();
            detalle.setOrden(orden);
            detalle.setVariante(variante);
            detalle.setCantidad(linea.cantidad());
            orden.getDetalles().add(detalle);
        });
    }

    @Override
    @Transactional
    public OrdenCompraDTO confirmar(Long id, ConfirmarOrdenRequest dto) {
        OrdenCompra orden = abierta(id);
        Map<Long, ConfirmarOrdenRequest.Linea> respuesta = porVariante(dto.detalles(), ConfirmarOrdenRequest.Linea::varianteId);
        if (!respuesta.keySet().equals(orden.getDetalles().stream().map(d -> d.getVariante().getId()).collect(Collectors.toSet()))) {
            throw new IllegalArgumentException("La orden cambió. Ábrela de nuevo y vuelve a confirmar.");
        }
        if (respuesta.values().stream().allMatch(l -> l.cantidad().signum() == 0)) {
            throw new IllegalArgumentException("El proveedor no tiene ningún producto: mejor anula la cotización.");
        }
        if (respuesta.values().stream().anyMatch(l -> l.cantidad().signum() > 0 && l.costoUnitario() == null)) {
            throw new IllegalArgumentException("Escribe el precio de cada producto que te manda.");
        }
        orden.getDetalles().forEach(d -> {
            ConfirmarOrdenRequest.Linea linea = respuesta.get(d.getVariante().getId());
            d.setCantidadConfirmada(linea.cantidad());
            d.setCostoUnitario(linea.cantidad().signum() > 0 ? linea.costoUnitario() : null);
        });
        orden.setEstado(Estado.CONFIRMADA);
        if (orden.getFechaConfirmacion() == null) orden.setFechaConfirmacion(LocalDate.now());
        return OrdenCompraDTO.de(orden, null);
    }

    @Override
    @Transactional
    public OrdenCompraDTO anular(Long id) {
        OrdenCompra orden = abierta(id);
        if (orden.getMontoPagado() != null) throw new IllegalArgumentException("Esta orden ya tiene un pago. Anula primero el pago.");
        orden.setEstado(Estado.ANULADA);
        return OrdenCompraDTO.de(orden, null);
    }

    @Override
    @Transactional
    public OrdenCompraDTO pagar(Long id, PagoOrdenRequest dto) {
        OrdenCompra orden = abierta(id);
        if (orden.getEstado() != Estado.CONFIRMADA) throw new IllegalArgumentException("Todavía es una cotización: primero confirma las cantidades y los precios del proveedor.");
        if (orden.getMontoPagado() != null) throw new IllegalArgumentException("Esta orden ya tiene un pago. Para corregirlo, anúlalo y regístralo otra vez.");
        BigDecimal total = OrdenCompraDTO.de(orden, null).total();
        if (dto.monto().compareTo(total) > 0) throw new IllegalArgumentException("El pago pasa del total de la orden, que es S/ " + total + ".");
        boolean deCaja = dto.metodoPago() == PagoProveedor.MetodoPagoProveedor.EFECTIVO_CAJA;
        if (deCaja) {
            arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                    .orElseThrow(() -> new IllegalArgumentException("La caja está cerrada. Ábrela para pagar con su efectivo.")).pagarProveedor(dto.monto());
        }
        orden.setMontoPagado(dto.monto());
        orden.setMetodoPago(dto.metodoPago());
        // De la caja abierta solo puede salir hoy
        orden.setFechaPago(deCaja || dto.fecha() == null || dto.fecha().equals(LocalDate.now()) ? LocalDateTime.now() : dto.fecha().atTime(12, 0));
        return OrdenCompraDTO.de(orden, null);
    }

    @Override
    @Transactional
    public OrdenCompraDTO anularPago(Long id) {
        OrdenCompra orden = abierta(id);
        if (orden.getMontoPagado() == null) throw new IllegalArgumentException("Esta orden no tiene pagos.");
        if (orden.getMetodoPago() == PagoProveedor.MetodoPagoProveedor.EFECTIVO_CAJA) {
            arqueoCajaRepository.devolverPagoProveedor(orden.getFechaPago(), orden.getMontoPagado());
        }
        orden.setMontoPagado(null);
        orden.setMetodoPago(null);
        orden.setFechaPago(null);
        return OrdenCompraDTO.de(orden, null);
    }

    private static <T> Map<Long, T> porVariante(List<T> lineas, Function<T, Long> varianteId) {
        return lineas.stream().collect(Collectors.toMap(varianteId, Function.identity(), (a, b) -> {
            throw new IllegalArgumentException("Hay un producto repetido en la orden.");
        }));
    }

    private OrdenCompra buscar(Long id) {
        return ordenRepository.findById(id).orElseThrow(() -> new RuntimeException("Orden no encontrada"));
    }

    private OrdenCompra abierta(Long id) {
        OrdenCompra orden = buscar(id);
        if (orden.getEstado() == Estado.RECIBIDA) throw new IllegalArgumentException("Esa orden ya llegó: no se puede cambiar.");
        if (orden.getEstado() == Estado.ANULADA) throw new IllegalArgumentException("Esa orden está anulada.");
        return orden;
    }
}
