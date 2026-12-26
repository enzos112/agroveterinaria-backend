package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.AgregarStockLoteDTO;
import com.agroveterinaria.gestion.dto.request.CorregirLoteDTO;
import com.agroveterinaria.gestion.dto.request.CrearProductoDTO;
import com.agroveterinaria.gestion.dto.request.CrearVarianteDTO;
import com.agroveterinaria.gestion.dto.request.VenderSueltoDTO;
import com.agroveterinaria.gestion.dto.response.ProductoResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProductoService {

    ProductoResponseDTO registrarProducto(CrearProductoDTO dto);

    ProductoResponseDTO actualizarProducto(Long id, CrearProductoDTO dto);

    ProductoResponseDTO agregarVariante(CrearVarianteDTO dto);
    ProductoResponseDTO actualizarVariante(Long id, CrearVarianteDTO dto);
    ProductoResponseDTO venderSuelto(Long id, VenderSueltoDTO dto);

    List<ProductoResponseDTO> listarTodos();

    List<ProductoResponseDTO> buscarPorNombre(String termino);

    ProductoResponseDTO abrirUnidad(Long varianteId);
    ProductoResponseDTO agregarLote(AgregarStockLoteDTO dto);
    ProductoResponseDTO corregirLote(Long loteId, CorregirLoteDTO dto);
    void eliminarProducto(Long id); // Agrega esto

    Page<ProductoResponseDTO> listarPaginado(Pageable pageable);
}