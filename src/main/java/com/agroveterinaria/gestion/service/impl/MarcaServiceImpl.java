package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.CrearMarcaDTO;
import com.agroveterinaria.gestion.dto.response.MarcaResponseDTO;
import com.agroveterinaria.gestion.model.Marca;
import com.agroveterinaria.gestion.repository.MarcaRepository;
import com.agroveterinaria.gestion.service.MarcaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MarcaServiceImpl implements MarcaService {

    private final MarcaRepository marcaRepository;

    @Override
    public Page<MarcaResponseDTO> listarPaginado(Pageable pageable) {
        return marcaRepository.findAll(pageable).map(this::mapToDTO);
    }

    @Override
    public List<MarcaResponseDTO> listarTodos() {
        return marcaRepository.findAll().stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public MarcaResponseDTO crear(CrearMarcaDTO dto) {
        String nombreUpper = dto.getNombre().toUpperCase();
        if (marcaRepository.existsByNombre(nombreUpper)) {
            throw new IllegalArgumentException("La marca '" + nombreUpper + "' ya existe.");
        }
        Marca marca = new Marca();
        marca.setNombre(nombreUpper);
        return mapToDTO(marcaRepository.save(marca));
    }

    @Override
    @Transactional
    public MarcaResponseDTO actualizar(Long id, CrearMarcaDTO dto) {
        Marca marca = marcaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Marca no encontrada"));
        String nombreUpper = dto.getNombre().toUpperCase();
        if (marcaRepository.existsByNombreAndIdNot(nombreUpper, id)) {
            throw new IllegalArgumentException("Ya existe otra marca con este nombre.");
        }
        marca.setNombre(nombreUpper);
        return mapToDTO(marcaRepository.save(marca));
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        if (!marcaRepository.existsById(id)) {
            throw new RuntimeException("Marca no encontrada");
        }
        marcaRepository.deleteById(id);
    }

    private MarcaResponseDTO mapToDTO(Marca entidad) {
        MarcaResponseDTO dto = new MarcaResponseDTO();
        dto.setId(entidad.getId());
        dto.setNombre(entidad.getNombre());
        return dto;
    }
}