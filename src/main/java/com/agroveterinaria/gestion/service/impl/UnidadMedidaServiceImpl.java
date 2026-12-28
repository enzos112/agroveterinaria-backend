package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.response.UnidadMedidaResponseDTO;
import com.agroveterinaria.gestion.model.UnidadMedida;
import com.agroveterinaria.gestion.repository.UnidadMedidaRepository;
import com.agroveterinaria.gestion.service.UnidadMedidaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UnidadMedidaServiceImpl implements UnidadMedidaService {

    private final UnidadMedidaRepository unidadRepository;

    @Override
    public List<UnidadMedidaResponseDTO> listarTodos() {
        return unidadRepository.findAll().stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    private UnidadMedidaResponseDTO mapToDTO(UnidadMedida entidad) {
        UnidadMedidaResponseDTO dto = new UnidadMedidaResponseDTO();
        dto.setId(entidad.getId());
        dto.setNombre(entidad.getNombre());
        dto.setAbreviatura(entidad.getAbreviatura());
        return dto;
    }
}