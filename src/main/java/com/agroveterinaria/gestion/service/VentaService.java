package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.DevolverProductoDTO;
import com.agroveterinaria.gestion.dto.request.RegistrarVentaDTO;
import com.agroveterinaria.gestion.dto.response.VentaResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface VentaService {
    VentaResponseDTO registrarVenta(RegistrarVentaDTO dto);
    Page<VentaResponseDTO> listar(LocalDate fecha, Pageable pageable);
    List<VentaResponseDTO> porCobrar(Long clienteId);
    VentaResponseDTO anular(Long id, String motivo);
    VentaResponseDTO devolver(Long id, DevolverProductoDTO dto);
}