package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.CrearProductoDTO;
import com.agroveterinaria.gestion.dto.request.CrearVarianteDTO;
import com.agroveterinaria.gestion.dto.response.ProductoResponseDTO;
import com.agroveterinaria.gestion.dto.response.VarianteResponseDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.ProductoService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductoServiceImpl implements ProductoService {

    private final ProductoRepository productoRepository;
    private final VarianteProductoRepository varianteRepository;
    private final CategoriaRepository categoriaRepository;
    private final LoteProductoRepository loteRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;
    private final MarcaRepository marcaRepository;
    private final ProveedorRepository proveedorRepository;

    @Override
    @Transactional
    public ProductoResponseDTO registrarProducto(CrearProductoDTO dto) {
        Categoria categoria = categoriaRepository.findById(dto.getCategoriaId())
                .orElseThrow(() -> new RuntimeException("Categoría no encontrada"));
        Marca marca = marcaRepository.findById(dto.getMarcaId())
                .orElseThrow(() -> new RuntimeException("Marca no encontrada"));
        UnidadMedida unidad = unidadMedidaRepository.findById(dto.getUnidadMedidaId())
                .orElseThrow(() -> new RuntimeException("Unidad no encontrada"));

        Producto producto = new Producto();
        producto.setNombre(dto.getNombre().toUpperCase());
        producto.setDescripcion(dto.getDescripcion());
        producto.setTieneVencimiento(dto.getTieneVencimiento());
        producto.setCodigoBarras(dto.getCodigoBarras());

        producto.setCategoria(categoria);
        producto.setMarca(marca);
        producto.setUnidadMedida(unidad);

        if (dto.getProveedorId() != null) {
            Proveedor proveedor = proveedorRepository.findById(dto.getProveedorId())
                    .orElseThrow(() -> new RuntimeException("Proveedor no encontrado"));
            producto.setProveedor(proveedor);
        }

        producto.setPrecioCompra(dto.getPrecioCompra());
        producto.setPrecioVenta(dto.getPrecioVenta());
        producto.setStockMinimo(dto.getStockMinimo());

        producto.setStock(BigDecimal.ZERO);
        producto.setStockGranel(0.0);

        Producto guardado = productoRepository.save(producto);

        crearVariantePorDefecto(guardado);

        return mapToDTO(guardado);
    }

    @Override
    @Transactional
    public ProductoResponseDTO actualizarProducto(Long id, CrearProductoDTO dto) {
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Producto no encontrado"));

        producto.setNombre(dto.getNombre().toUpperCase());
        producto.setCodigoBarras(dto.getCodigoBarras());
        producto.setDescripcion(dto.getDescripcion());
        producto.setTieneVencimiento(dto.getTieneVencimiento());
        producto.setPrecioCompra(dto.getPrecioCompra());
        producto.setPrecioVenta(dto.getPrecioVenta());
        producto.setStockMinimo(dto.getStockMinimo());

        // Actualizar Relaciones
        if (!producto.getCategoria().getId().equals(dto.getCategoriaId())) {
            Categoria c = categoriaRepository.findById(dto.getCategoriaId())
                    .orElseThrow(() -> new RuntimeException("Categoría no encontrada"));
            producto.setCategoria(c);
        }

        if (!producto.getMarca().getId().equals(dto.getMarcaId())) {
            Marca m = marcaRepository.findById(dto.getMarcaId())
                    .orElseThrow(() -> new RuntimeException("Marca no encontrada"));
            producto.setMarca(m);
        }

        if (!producto.getUnidadMedida().getId().equals(dto.getUnidadMedidaId())) {
            UnidadMedida u = unidadMedidaRepository.findById(dto.getUnidadMedidaId())
                    .orElseThrow(() -> new RuntimeException("Unidad no encontrada"));
            producto.setUnidadMedida(u);
        }

        if (dto.getProveedorId() != null) {
            Proveedor p = proveedorRepository.findById(dto.getProveedorId())
                    .orElseThrow(() -> new RuntimeException("Proveedor no encontrado"));
            producto.setProveedor(p);
        } else {
            producto.setProveedor(null);
        }

        Producto actualizado = productoRepository.save(producto);
        return mapToDTO(actualizado);
    }

    @Override
    @Transactional
    public ProductoResponseDTO agregarVariante(CrearVarianteDTO dto) {
        Producto producto = productoRepository.findById(dto.getProductoId())
                .orElseThrow(() -> new RuntimeException("Producto padre no encontrado"));

        VarianteProducto variante = new VarianteProducto();
        variante.setProducto(producto);
        variante.setNombreVariante(dto.getNombreVariante());
        variante.setUnidadMedida(dto.getUnidadMedida());

        variante.setPrecioVentaPublico(dto.getPrecioVentaPublico());
        variante.setPrecioVentaMayorista(dto.getPrecioVentaMayorista());
        variante.setStockMinimoAlerta(dto.getStockMinimoAlerta());
        variante.setSePuedeAbrir(dto.isSePuedeAbrir());

        if (dto.getFactorConversion() != null) {
            variante.setFactorConversion(dto.getFactorConversion());
        }

        varianteRepository.save(variante);
        return mapToDTO(producto);
    }

    @Override
    public List<ProductoResponseDTO> listarTodos() {
        return productoRepository.findAll().stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    public List<ProductoResponseDTO> buscarPorNombre(String termino) {
        return productoRepository.findByNombreContainingIgnoreCase(termino).stream()
                .map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    public Page<ProductoResponseDTO> listarPaginado(Pageable pageable) {
        return productoRepository.findAll(pageable)
                .map(this::mapToDTO);
    }

    @Override
    @Transactional
    public Producto abrirUnidad(Long idProducto) {
        Producto producto = productoRepository.findById(idProducto)
                .orElseThrow(() -> new RuntimeException("Producto no encontrado"));

        if (producto.getStock() == null || producto.getStock().compareTo(BigDecimal.ONE) < 0) {
            throw new RuntimeException("No hay suficiente stock cerrado para abrir.");
        }

        List<VarianteProducto> variantes = varianteRepository.findByProductoId(idProducto);
        Double factor = 1.0;

        if (producto.getFactorConversion() != null && producto.getFactorConversion() > 0) {
            factor = producto.getFactorConversion();
        } else if (!variantes.isEmpty()) {
            for (VarianteProducto v : variantes) {
                if (v.getFactorConversion() != null && v.getFactorConversion().compareTo(BigDecimal.ONE) > 0) {
                    factor = v.getFactorConversion().doubleValue();
                    break;
                }
            }
        }

        producto.setStock(producto.getStock().subtract(BigDecimal.ONE));

        Double granelActual = (producto.getStockGranel() == null) ? 0.0 : producto.getStockGranel();
        producto.setStockGranel(granelActual + factor);

        return productoRepository.save(producto);
    }

    @Override
    @Transactional
    public void eliminarProducto(Long id) {
        if (!productoRepository.existsById(id)) {
            throw new RuntimeException("El producto no existe");
        }
        List<VarianteProducto> variantes = varianteRepository.findByProductoId(id);
        if (!variantes.isEmpty()) {
            varianteRepository.deleteAll(variantes);
        }
        productoRepository.deleteById(id);
    }

    private void crearVariantePorDefecto(Producto producto) {
        VarianteProducto variante = new VarianteProducto();
        variante.setProducto(producto);

        String nombreUnidad = producto.getUnidadMedida().getNombre();
        variante.setNombreVariante(nombreUnidad);

        try {
            variante.setUnidadMedida(VarianteProducto.UnidadMedida.valueOf(nombreUnidad.toUpperCase()));
        } catch (IllegalArgumentException | NullPointerException e) {
            variante.setUnidadMedida(VarianteProducto.UnidadMedida.UNIDAD);
        }

        variante.setPrecioVentaPublico(producto.getPrecioVenta());
        variante.setFactorConversion(BigDecimal.ONE);

        variante.setStockMinimoAlerta(BigDecimal.valueOf(5));

        variante.setSePuedeAbrir(false);

        varianteRepository.save(variante);
    }

    private ProductoResponseDTO mapToDTO(Producto entidad) {
        ProductoResponseDTO dto = new ProductoResponseDTO();
        dto.setId(entidad.getId());
        dto.setNombre(entidad.getNombre());
        dto.setCategoria(entidad.getCategoria().getNombre());

        if (entidad.getMarca() != null) {
            dto.setMarca(entidad.getMarca().getNombre());
        }

        dto.setTieneVencimiento(entidad.isTieneVencimiento());
        dto.setCodigoBarras(entidad.getCodigoBarras());
        dto.setPrecioVenta(entidad.getPrecioVenta());
        dto.setPrecioCompra(entidad.getPrecioCompra());

        dto.setStock(entidad.getStock());

        dto.setStockMinimo(entidad.getStockMinimo());

        if (entidad.getUnidadMedida() != null) {
            dto.setUnidadMedidaId(entidad.getUnidadMedida().getId());
            dto.setUnidadMedida(entidad.getUnidadMedida().getNombre());
        }

        if (entidad.getProveedor() != null) {
            dto.setProveedorId(entidad.getProveedor().getId());
        }

        List<VarianteProducto> variantes = varianteRepository.findByProductoId(entidad.getId());
        List<VarianteResponseDTO> variantesDTO = variantes.stream()
                .map(this::mapVarianteToDTO)
                .collect(Collectors.toList());

        dto.setPresentaciones(variantesDTO);
        return dto;
    }

    private VarianteResponseDTO mapVarianteToDTO(VarianteProducto v) {
        VarianteResponseDTO dto = new VarianteResponseDTO();
        dto.setId(v.getId());
        String marca = v.getProducto().getMarca() != null ? " - " + v.getProducto().getMarca().getNombre() : "";
        dto.setNombreCompleto(v.getProducto().getNombre() + marca + " (" + v.getNombreVariante() + ")");
        dto.setPrecioVenta(v.getPrecioVentaPublico());
        dto.setUnidad(v.getUnidadMedida());
        dto.setSePuedeAbrir(v.isSePuedeAbrir());

        BigDecimal stockTotal = loteRepository.obtenerStockTotal(v.getId());
        if (stockTotal == null) stockTotal = BigDecimal.ZERO;
        dto.setStockActual(stockTotal);
        dto.setStockBajo(stockTotal.compareTo(v.getStockMinimoAlerta()) <= 0);

        if (v.getProducto().isTieneVencimiento()) {
            LoteProducto loteMasViejo = loteRepository
                    .findFirstByVarianteIdAndStockActualGreaterThanOrderByFechaVencimientoAsc(v.getId(), BigDecimal.ZERO);
            if (loteMasViejo != null) {
                dto.setFechaVencimientoMasProxima(loteMasViejo.getFechaVencimiento());
            }
        }
        return dto;
    }
}