package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.CrearMarcaDTO;
import com.agroveterinaria.gestion.dto.response.MarcaResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface MarcaService {
    Page<MarcaResponseDTO> listarPaginado(Pageable pageable);
    List<MarcaResponseDTO> listarTodos(); // Para los Selects
    MarcaResponseDTO crear(CrearMarcaDTO dto);
    MarcaResponseDTO actualizar(Long id, CrearMarcaDTO dto);
    void eliminar(Long id);
}