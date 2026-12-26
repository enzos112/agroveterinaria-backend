package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.CrearProductoDTO;
import com.agroveterinaria.gestion.dto.request.CrearVarianteDTO;
import com.agroveterinaria.gestion.dto.response.ProductoResponseDTO;
import com.agroveterinaria.gestion.model.Producto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductoService {

    ProductoResponseDTO registrarProducto(CrearProductoDTO dto);

    ProductoResponseDTO actualizarProducto(Long id, CrearProductoDTO dto);

    ProductoResponseDTO agregarVariante(CrearVarianteDTO dto);

    List<ProductoResponseDTO> listarTodos();

    List<ProductoResponseDTO> buscarPorNombre(String termino);

    Producto abrirUnidad(Long idProducto);
    void eliminarProducto(Long id); // Agrega esto

    Page<ProductoResponseDTO> listarPaginado(Pageable pageable);
}