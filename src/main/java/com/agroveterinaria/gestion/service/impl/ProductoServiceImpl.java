package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.AgregarStockLoteDTO;
import com.agroveterinaria.gestion.dto.request.CorregirLoteDTO;
import com.agroveterinaria.gestion.dto.request.CrearProductoDTO;
import com.agroveterinaria.gestion.dto.request.CrearVarianteDTO;
import com.agroveterinaria.gestion.dto.response.LoteResponseDTO;
import com.agroveterinaria.gestion.dto.response.ProductoResponseDTO;
import com.agroveterinaria.gestion.dto.response.VarianteResponseDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.InventarioService;
import com.agroveterinaria.gestion.service.ProductoService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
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
    private final InventarioService inventarioService;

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
    public ProductoResponseDTO abrirUnidad(Long varianteId) {
        return mapToDTO(inventarioService.abrirUnidad(varianteId));
    }

    @Override
    @Transactional
    public ProductoResponseDTO agregarLote(AgregarStockLoteDTO dto) {
        return mapToDTO(inventarioService.agregarLote(dto));
    }

    @Override
    @Transactional
    public ProductoResponseDTO corregirLote(Long loteId, CorregirLoteDTO dto) {
        return mapToDTO(inventarioService.corregirLote(loteId, dto));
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

        variante.setNombreVariante(producto.getUnidadMedida().getNombre());
        variante.setUnidadMedida(medidaDe(producto.getUnidadMedida()));
        variante.setPrecioVentaPublico(producto.getPrecioVenta());
        variante.setFactorConversion(BigDecimal.ONE);

        variante.setStockMinimoAlerta(BigDecimal.valueOf(5));

        variante.setSePuedeAbrir(false);

        varianteRepository.save(variante);
    }

    /** De la medida depende que se pueda vender por fracciones: «KILOGRAMO» tiene que contar como KG. */
    private static VarianteProducto.UnidadMedida medidaDe(UnidadMedida unidad) {
        for (String texto : List.of(unidad.getNombre(), unidad.getAbreviatura())) {
            switch (texto.trim().toUpperCase()) {
                case "KG", "KGS", "KILO", "KILOS", "KILOGRAMO", "KILOGRAMOS": return VarianteProducto.UnidadMedida.KG;
                case "L", "LT", "LTS", "LITRO", "LITROS": return VarianteProducto.UnidadMedida.LITRO;
                case "ML", "MILILITRO", "MILILITROS": return VarianteProducto.UnidadMedida.ML;
                case "M", "MT", "MTS", "METRO", "METROS": return VarianteProducto.UnidadMedida.METRO;
                case "CAJA", "CAJAS": return VarianteProducto.UnidadMedida.CAJA;
            }
        }
        return VarianteProducto.UnidadMedida.UNIDAD;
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
        // El total incluye lo vencido, pero en pantalla solo cuenta lo que se puede vender
        BigDecimal vencido = BigDecimal.ZERO;
        for (int i = 0; i < variantes.size(); i++) {
            vencido = vencido.add(variantesDTO.get(i).getStockVencido().multiply(variantes.get(i).getFactorConversion()));
        }
        dto.setStock(entidad.getStock().subtract(vencido));
        return dto;
    }

    private VarianteResponseDTO mapVarianteToDTO(VarianteProducto v) {
        VarianteResponseDTO dto = new VarianteResponseDTO();
        dto.setId(v.getId());
        String marca = v.getProducto().getMarca() != null ? " - " + v.getProducto().getMarca().getNombre() : "";
        dto.setNombreCompleto(v.getProducto().getNombre() + marca + " (" + v.getNombreVariante() + ")");
        dto.setPrecioVenta(v.getPrecioVentaPublico());
        dto.setPrecioMinimo(inventarioService.precioMinimo(v));
        dto.setUnidad(v.getUnidadMedida());
        dto.setSePuedeAbrir(v.isSePuedeAbrir());

        List<LoteProducto> lotes = loteRepository.conStock(v.getId());
        LocalDate hoy = LocalDate.now();
        BigDecimal vendible = BigDecimal.ZERO, vencido = BigDecimal.ZERO;
        for (LoteProducto lote : lotes) {
            if (lote.vencido(hoy)) vencido = vencido.add(lote.getStockActual());
            else vendible = vendible.add(lote.getStockActual());
        }
        dto.setStockActual(vendible);
        dto.setStockVencido(vencido);
        dto.setStockBajo(vendible.compareTo(v.getStockMinimoAlerta()) <= 0);
        // Vienen ordenados por vencimiento, con los que no vencen al final
        if (!lotes.isEmpty()) dto.setFechaVencimientoMasProxima(lotes.getFirst().getFechaVencimiento());
        dto.setLotes(lotes.stream()
                .map(l -> new LoteResponseDTO(l.getId(), l.getFechaVencimiento(), l.getStockActual())).toList());

        return dto;
    }
}