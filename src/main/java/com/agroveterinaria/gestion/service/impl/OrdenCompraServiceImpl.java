package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.ConfirmarOrdenRequest;
import com.agroveterinaria.gestion.dto.request.OrdenCompraRequest;
import com.agroveterinaria.gestion.dto.response.OrdenCompraDTO;
import com.agroveterinaria.gestion.model.DetalleOrden;
import com.agroveterinaria.gestion.model.OrdenCompra;
import com.agroveterinaria.gestion.model.OrdenCompra.Estado;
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

    @Override
    @Transactional(readOnly = true)
    public Page<OrdenCompraDTO> listar(Estado estado, Pageable pageable) {
        return ordenRepository.listar(estado, pageable).map(o -> OrdenCompraDTO.de(o, null));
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
        orden.setEstado(Estado.PENDIENTE);
        llenar(orden, dto);
        return OrdenCompraDTO.de(orden, null);
    }

    private void llenar(OrdenCompra orden, OrdenCompraRequest dto) {
        Map<Long, BigDecimal> cantidades = cantidades(dto.detalles());
        if (cantidades.values().stream().anyMatch(c -> c.signum() == 0)) throw new IllegalArgumentException("Escribe cuánto quieres pedir de cada producto.");
        orden.setProveedor(proveedorRepository.findById(dto.proveedorId()).orElseThrow(() -> new RuntimeException("Proveedor no encontrado")));
        orden.setNota(dto.nota() == null || dto.nota().isBlank() ? null : dto.nota().trim());
        Map<Long, VarianteProducto> variantes = varianteRepository.findAllById(cantidades.keySet()).stream()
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
        Map<Long, BigDecimal> cantidades = cantidades(dto.detalles());
        if (!cantidades.keySet().equals(orden.getDetalles().stream().map(d -> d.getVariante().getId()).collect(Collectors.toSet()))) {
            throw new IllegalArgumentException("La orden cambió. Ábrela de nuevo y vuelve a confirmar.");
        }
        if (cantidades.values().stream().allMatch(c -> c.signum() == 0)) {
            throw new IllegalArgumentException("El proveedor no tiene ningún producto: mejor anula la orden.");
        }
        orden.getDetalles().forEach(d -> d.setCantidadConfirmada(cantidades.get(d.getVariante().getId())));
        orden.setEstado(Estado.CONFIRMADA);
        return OrdenCompraDTO.de(orden, null);
    }

    @Override
    @Transactional
    public OrdenCompraDTO anular(Long id) {
        OrdenCompra orden = abierta(id);
        orden.setEstado(Estado.ANULADA);
        return OrdenCompraDTO.de(orden, null);
    }

    private static Map<Long, BigDecimal> cantidades(List<OrdenCompraRequest.Linea> lineas) {
        return lineas.stream().collect(Collectors.toMap(OrdenCompraRequest.Linea::varianteId, OrdenCompraRequest.Linea::cantidad, (a, b) -> {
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
