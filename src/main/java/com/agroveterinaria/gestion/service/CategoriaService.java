package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.CrearCategoriaDTO;
import com.agroveterinaria.gestion.dto.response.CategoriaResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface CategoriaService {
    Page<CategoriaResponseDTO> listarPaginado(Pageable pageable);
    List<CategoriaResponseDTO> listarTodos(); // Para los Selects
    CategoriaResponseDTO crear(CrearCategoriaDTO dto);
    CategoriaResponseDTO actualizar(Long id, CrearCategoriaDTO dto);
    void eliminar(Long id);
}