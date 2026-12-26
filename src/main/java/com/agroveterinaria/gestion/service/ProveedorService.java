package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.CrearProveedorDTO;
import com.agroveterinaria.gestion.dto.response.ProveedorResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface ProveedorService {
    Page<ProveedorResponseDTO> listarPaginado(Pageable pageable);
    List<ProveedorResponseDTO> listarTodos(); // Para los Selects
    ProveedorResponseDTO crear(CrearProveedorDTO dto);
    ProveedorResponseDTO actualizar(Long id, CrearProveedorDTO dto);
    void eliminar(Long id);
}