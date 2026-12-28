package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.RegistrarCompraDTO;
import com.agroveterinaria.gestion.dto.response.CompraRegistradaDTO;
import com.agroveterinaria.gestion.dto.response.CompraPorPagarDTO;
import com.agroveterinaria.gestion.dto.response.DeudaProveedorDTO;
import com.agroveterinaria.gestion.dto.request.PagoCompraRequest;
import com.agroveterinaria.gestion.model.Compra;
import com.agroveterinaria.gestion.model.PagoProveedor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface CompraService {
    CompraRegistradaDTO registrarCompra(RegistrarCompraDTO dto);
    Page<Compra> listarCompras(Long proveedorId, Compra.EstadoPagoCompra estadoPago, LocalDate fechaInicio, LocalDate fechaFin, Pageable pageable);
    List<DeudaProveedorDTO> obtenerDeudasPorProveedor();
    List<CompraPorPagarDTO> porPagarA(Long proveedorId);
    List<PagoProveedor> listarPagos(Long compraId);
    Compra pagar(Long compraId, PagoCompraRequest dto);
    /** Un solo pago para todo lo que se le debe: cubre primero las compras más antiguas. */
    void pagarDeudas(Long proveedorId, PagoCompraRequest dto);
    Compra anularPago(Long compraId, Long pagoId);
}