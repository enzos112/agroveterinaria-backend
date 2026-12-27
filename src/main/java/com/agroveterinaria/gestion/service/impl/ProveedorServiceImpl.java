package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.CrearProveedorDTO;
import com.agroveterinaria.gestion.dto.response.ProveedorResponseDTO;
import com.agroveterinaria.gestion.model.Proveedor;
import com.agroveterinaria.gestion.repository.ProveedorRepository;
import com.agroveterinaria.gestion.service.ProveedorService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProveedorServiceImpl implements ProveedorService {

    private final ProveedorRepository proveedorRepository;

    @Override
    public Page<ProveedorResponseDTO> listarPaginado(Pageable pageable) {
        return proveedorRepository.findAll(pageable).map(this::mapToDTO);
    }

    @Override
    public List<ProveedorResponseDTO> listarTodos() {
        return proveedorRepository.findAll().stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ProveedorResponseDTO crear(CrearProveedorDTO dto) {
        // --- VALIDACIONES QUE TENÍAS EN EL CONTROLLER ---
        if (dto.getRuc() != null && proveedorRepository.existsByRuc(dto.getRuc())) {
            throw new IllegalArgumentException("El RUC " + dto.getRuc() + " ya está registrado.");
        }
        if (dto.getTelefono() != null && proveedorRepository.existsByTelefono(dto.getTelefono())) {
            throw new IllegalArgumentException("El teléfono " + dto.getTelefono() + " ya está registrado.");
        }
        if (dto.getEmail() != null && !dto.getEmail().isEmpty()) {
            if (proveedorRepository.existsByEmail(dto.getEmail())) {
                throw new IllegalArgumentException("El email " + dto.getEmail() + " ya está registrado.");
            }
        }
        // ------------------------------------------------

        Proveedor proveedor = new Proveedor();
        proveedor.setNombreEmpresa(dto.getNombreEmpresa().toUpperCase());
        proveedor.setRuc(dto.getRuc());
        proveedor.setTelefono(dto.getTelefono());
        proveedor.setContacto(dto.getContacto());
        proveedor.setDireccion(dto.getDireccion());
        proveedor.setEmail(dto.getEmail());

        return mapToDTO(proveedorRepository.save(proveedor));
    }

    @Override
    @Transactional
    public ProveedorResponseDTO actualizar(Long id, CrearProveedorDTO dto) {
        if (!proveedorRepository.existsById(id)) {
            throw new RuntimeException("Proveedor no encontrado");
        }

        // --- VALIDACIONES DE DUPLICADOS (Excluyendo ID propio) ---
        if (dto.getRuc() != null && proveedorRepository.existsByRucAndIdNot(dto.getRuc(), id)) {
            throw new IllegalArgumentException("El RUC ya pertenece a otro proveedor.");
        }
        if (dto.getTelefono() != null && proveedorRepository.existsByTelefonoAndIdNot(dto.getTelefono(), id)) {
            throw new IllegalArgumentException("El teléfono ya pertenece a otro proveedor.");
        }
        if (dto.getEmail() != null && !dto.getEmail().isEmpty()) {
            if (proveedorRepository.existsByEmailAndIdNot(dto.getEmail(), id)) {
                throw new IllegalArgumentException("El email ya pertenece a otro proveedor.");
            }
        }
        // ---------------------------------------------------------

        Proveedor proveedor = proveedorRepository.findById(id).get();
        proveedor.setNombreEmpresa(dto.getNombreEmpresa().toUpperCase());
        proveedor.setRuc(dto.getRuc());
        proveedor.setTelefono(dto.getTelefono());
        proveedor.setContacto(dto.getContacto());
        proveedor.setDireccion(dto.getDireccion());
        proveedor.setEmail(dto.getEmail());

        return mapToDTO(proveedorRepository.save(proveedor));
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        if (!proveedorRepository.existsById(id)) throw new RuntimeException("Proveedor no encontrado");
        proveedorRepository.deleteById(id);
    }

    private ProveedorResponseDTO mapToDTO(Proveedor p) {
        ProveedorResponseDTO dto = new ProveedorResponseDTO();
        dto.setId(p.getId());
        dto.setNombreEmpresa(p.getNombreEmpresa());
        dto.setRuc(p.getRuc());
        dto.setTelefono(p.getTelefono());
        dto.setEmail(p.getEmail());
        dto.setDireccion(p.getDireccion());
        dto.setContacto(p.getContacto());
        return dto;
    }
}