package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.CrearUnidadDTO;
import com.agroveterinaria.gestion.dto.response.UnidadMedidaResponseDTO;
import com.agroveterinaria.gestion.model.UnidadMedida;
import com.agroveterinaria.gestion.repository.UnidadMedidaRepository;
import com.agroveterinaria.gestion.service.UnidadMedidaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UnidadMedidaServiceImpl implements UnidadMedidaService {

    private final UnidadMedidaRepository unidadRepository;

    @Override
    public Page<UnidadMedidaResponseDTO> listarPaginado(Pageable pageable) {
        return unidadRepository.findAll(pageable).map(this::mapToDTO);
    }

    @Override
    public List<UnidadMedidaResponseDTO> listarTodos() {
        return unidadRepository.findAll().stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public UnidadMedidaResponseDTO crear(CrearUnidadDTO dto) {
        UnidadMedida unidad = new UnidadMedida();
        unidad.setNombre(dto.getNombre().toUpperCase());
        unidad.setAbreviatura(dto.getAbreviatura().toUpperCase());
        return mapToDTO(unidadRepository.save(unidad));
    }

    @Override
    @Transactional
    public UnidadMedidaResponseDTO actualizar(Long id, CrearUnidadDTO dto) {
        UnidadMedida unidad = unidadRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Unidad no encontrada"));
        unidad.setNombre(dto.getNombre().toUpperCase());
        unidad.setAbreviatura(dto.getAbreviatura().toUpperCase());
        return mapToDTO(unidadRepository.save(unidad));
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        if (!unidadRepository.existsById(id)) {
            throw new RuntimeException("Unidad no encontrada");
        }
        unidadRepository.deleteById(id);
    }

    private UnidadMedidaResponseDTO mapToDTO(UnidadMedida entidad) {
        UnidadMedidaResponseDTO dto = new UnidadMedidaResponseDTO();
        dto.setId(entidad.getId());
        dto.setNombre(entidad.getNombre());
        dto.setAbreviatura(entidad.getAbreviatura());
        return dto;
    }
}