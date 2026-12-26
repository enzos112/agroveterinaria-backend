package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.CrearUnidadDTO;
import com.agroveterinaria.gestion.dto.response.UnidadMedidaResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface UnidadMedidaService {
    Page<UnidadMedidaResponseDTO> listarPaginado(Pageable pageable);
    List<UnidadMedidaResponseDTO> listarTodos(); // Para los Selects
    UnidadMedidaResponseDTO crear(CrearUnidadDTO dto);
    UnidadMedidaResponseDTO actualizar(Long id, CrearUnidadDTO dto);
    void eliminar(Long id);
}