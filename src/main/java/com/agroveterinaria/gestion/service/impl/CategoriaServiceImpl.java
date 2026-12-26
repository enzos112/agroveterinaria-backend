package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.CrearCategoriaDTO;
import com.agroveterinaria.gestion.dto.response.CategoriaResponseDTO;
import com.agroveterinaria.gestion.model.Categoria;
import com.agroveterinaria.gestion.repository.CategoriaRepository;
import com.agroveterinaria.gestion.service.CategoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoriaServiceImpl implements CategoriaService {

    private final CategoriaRepository categoriaRepository;

    @Override
    public Page<CategoriaResponseDTO> listarPaginado(Pageable pageable) {
        return categoriaRepository.findAll(pageable).map(this::mapToDTO);
    }

    @Override
    public List<CategoriaResponseDTO> listarTodos() {
        return categoriaRepository.findAll().stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CategoriaResponseDTO crear(CrearCategoriaDTO dto) {
        String nombreUpper = dto.getNombre().toUpperCase();
        // VALIDACIÓN
        if (categoriaRepository.existsByNombre(nombreUpper)) {
            throw new IllegalArgumentException("La categoría '" + nombreUpper + "' ya existe.");
        }

        Categoria categoria = new Categoria();
        categoria.setNombre(nombreUpper);
        categoria.setDescripcion(dto.getDescripcion());
        return mapToDTO(categoriaRepository.save(categoria));
    }

    @Override
    @Transactional
    public CategoriaResponseDTO actualizar(Long id, CrearCategoriaDTO dto) {
        if (!categoriaRepository.existsById(id)) throw new RuntimeException("No encontrado");

        String nombreUpper = dto.getNombre().toUpperCase();
        if (categoriaRepository.existsByNombreAndIdNot(nombreUpper, id)) {
            throw new IllegalArgumentException("Ya existe otra categoría con este nombre.");
        }

        Categoria categoria = categoriaRepository.findById(id).get();
        categoria.setNombre(nombreUpper);
        categoria.setDescripcion(dto.getDescripcion());
        return mapToDTO(categoriaRepository.save(categoria));
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        if (!categoriaRepository.existsById(id)) {
            throw new RuntimeException("Categoría no encontrada");
        }
        // Aquí podrías validar si hay productos usando esta categoría antes de borrar
        categoriaRepository.deleteById(id);
    }

    private CategoriaResponseDTO mapToDTO(Categoria entidad) {
        CategoriaResponseDTO dto = new CategoriaResponseDTO();
        dto.setId(entidad.getId());
        dto.setNombre(entidad.getNombre());
        dto.setDescripcion(entidad.getDescripcion());
        return dto;
    }
}