package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.RegistrarCompraDTO;
import com.agroveterinaria.gestion.dto.response.DeudaProveedorDTO;
import com.agroveterinaria.gestion.model.Compra;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface CompraService {
    Compra registrarCompra(RegistrarCompraDTO dto);
    Page<Compra> listarCompras(Long proveedorId, Compra.EstadoPagoCompra estadoPago, LocalDate fechaInicio, LocalDate fechaFin, Pageable pageable);
    List<DeudaProveedorDTO> obtenerDeudasPorProveedor();
}