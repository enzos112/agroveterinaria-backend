package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.AgregarStockLoteDTO;
import com.agroveterinaria.gestion.dto.request.CorregirLoteDTO;
import com.agroveterinaria.gestion.dto.request.CrearProductoDTO;
import com.agroveterinaria.gestion.dto.request.CrearVarianteDTO;
import com.agroveterinaria.gestion.dto.request.VenderSueltoDTO;
import com.agroveterinaria.gestion.dto.response.LoteResponseDTO;
import com.agroveterinaria.gestion.dto.response.ProductoResponseDTO;
import com.agroveterinaria.gestion.dto.response.VarianteResponseDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.HistorialPrecios;
import com.agroveterinaria.gestion.service.InventarioService;
import com.agroveterinaria.gestion.service.ProductoService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private final HistorialPrecios historialPrecios;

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
        producto.setMedida(medidaPara(unidad, dto.getMedida()));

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

        crearVariantePorDefecto(guardado, dto.getMargen());
        if (dto.getEnvase() != null) {
            VarianteProducto envase = new VarianteProducto();
            envase.setProducto(guardado);
            envase.setNombreVariante(dto.getEnvase().getNombre().trim().toUpperCase());
            envase.setUnidadMedida(VarianteProducto.UnidadMedida.UNIDAD);
            envase.setFactorConversion(dto.getEnvase().getContenido());
            envase.setPrecioVentaPublico(dto.getEnvase().getPrecioVenta());
            envase.setMargen(dto.getEnvase().getMargen());
            envase.setSePuedeAbrir(true);
            guardarSinPerder(envase);
        }

        historialPrecios.anotar(List.of(guardado.getId()), CambioPrecio.Motivo.EDICION);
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
            // Solo cambia el nombre de la unidad; las cantidades quedan igual
            suelta(producto).ifPresent(v -> {
                if (v.getNombreVariante().equals(producto.getUnidadMedida().getNombre())) v.setNombreVariante(u.getNombre());
                v.setUnidadMedida(medidaDe(u));
            });
            producto.setUnidadMedida(u);
        }
        producto.setMedida(medidaPara(producto.getUnidadMedida(), dto.getMedida()));
        suelta(producto).ifPresent(v -> {
            v.setPrecioVentaPublico(dto.getPrecioVenta());
            v.setMargen(dto.getMargen());
            guardarSinPerder(v);
        });

        if (dto.getProveedorId() != null) {
            Proveedor p = proveedorRepository.findById(dto.getProveedorId())
                    .orElseThrow(() -> new RuntimeException("Proveedor no encontrado"));
            producto.setProveedor(p);
        } else {
            producto.setProveedor(null);
        }

        Producto actualizado = productoRepository.save(producto);
        historialPrecios.anotar(List.of(actualizado.getId()), CambioPrecio.Motivo.EDICION);
        return mapToDTO(actualizado);
    }

    @Override
    @Transactional
    public ProductoResponseDTO agregarVariante(CrearVarianteDTO dto) {
        Producto producto = productoRepository.findById(dto.getProductoId())
                .orElseThrow(() -> new RuntimeException("Producto padre no encontrado"));

        VarianteProducto variante = new VarianteProducto();
        variante.setProducto(producto);
        variante.setUnidadMedida(VarianteProducto.UnidadMedida.UNIDAD);
        llenarEnvase(variante, dto);
        copiar(dto, variante);
        guardarSinPerder(variante);
        historialPrecios.anotar(List.of(producto.getId()), CambioPrecio.Motivo.EDICION);
        return mapToDTO(producto);
    }

    @Override
    @Transactional
    public ProductoResponseDTO actualizarVariante(Long id, CrearVarianteDTO dto) {
        VarianteProducto variante = varianteRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Presentación no encontrada"));
        Producto producto = variante.getProducto();
        copiar(dto, variante);
        if (esSuelta(variante)) {
            producto.setPrecioVenta(dto.getPrecioVentaPublico());
        } else {
            llenarEnvase(variante, dto);
        }
        guardarSinPerder(variante);
        inventarioService.actualizarTotal(producto);
        historialPrecios.anotar(List.of(producto.getId()), CambioPrecio.Motivo.EDICION);
        return mapToDTO(producto);
    }

    /** Lo que hasta hoy se vendía solo entero pasa a ser el envase, y se agrega lo que trae dentro como nueva unidad base. */
    @Override
    @Transactional
    public ProductoResponseDTO venderSuelto(Long id, VenderSueltoDTO dto) {
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Producto no encontrado"));
        List<VarianteProducto> variantes = varianteRepository.findByProductoId(id);
        if (variantes.size() != 1 || !esSuelta(variantes.getFirst())) {
            throw new IllegalArgumentException("Este producto ya tiene varias presentaciones. Corrige las que tiene.");
        }
        UnidadMedida unidad = unidadMedidaRepository.findById(dto.getUnidadMedidaId())
                .orElseThrow(() -> new RuntimeException("Unidad no encontrada"));
        if (unidad.getId().equals(producto.getUnidadMedida().getId())) {
            throw new IllegalArgumentException("Lo que trae dentro debe ser distinto de " + unidad.getNombre() + ".");
        }

        VarianteProducto envase = variantes.getFirst();
        envase.setFactorConversion(dto.getContenido());
        envase.setUnidadMedida(VarianteProducto.UnidadMedida.UNIDAD);
        envase.setSePuedeAbrir(true);

        producto.setUnidadMedida(unidad);
        producto.setMedida(medidaPara(unidad, producto.getMedida()));
        producto.setPrecioCompra(producto.getPrecioCompra().divide(dto.getContenido(), 2, RoundingMode.HALF_UP).max(new BigDecimal("0.01")));
        producto.setPrecioVenta(dto.getPrecioVenta());
        producto.setStockMinimo(dto.getContenido().multiply(BigDecimal.valueOf(producto.getStockMinimo())).intValue());
        crearVariantePorDefecto(producto, dto.getMargen());
        guardarSinPerder(envase);
        inventarioService.actualizarTotal(producto);
        historialPrecios.anotar(List.of(producto.getId()), CambioPrecio.Motivo.EDICION);
        return mapToDTO(producto);
    }

    private static void copiar(CrearVarianteDTO dto, VarianteProducto variante) {
        variante.setNombreVariante(dto.getNombreVariante().trim());
        variante.setPrecioVentaPublico(dto.getPrecioVentaPublico());
        variante.setMargen(dto.getMargen());
        variante.setPrecioVentaMayorista(dto.getPrecioVentaMayorista());
        variante.setStockMinimoAlerta(dto.getStockMinimoAlerta());
    }

    private static void llenarEnvase(VarianteProducto variante, CrearVarianteDTO dto) {
        if (dto.getFactorConversion().compareTo(BigDecimal.ONE) <= 0) {
            throw new IllegalArgumentException("Un saco o caja debe traer más de 1 "
                    + variante.getProducto().getUnidadMedida().getNombre() + ".");
        }
        variante.setFactorConversion(dto.getFactorConversion());
        variante.setSePuedeAbrir(dto.isSePuedeAbrir());
    }

    private static boolean esSuelta(VarianteProducto variante) {
        return variante.getFactorConversion().compareTo(BigDecimal.ONE) == 0;
    }

    /** La presentación que se cuenta de una en una en la unidad base. */
    private Optional<VarianteProducto> suelta(Producto producto) {
        return varianteRepository.findByProductoId(producto.getId()).stream().filter(ProductoServiceImpl::esSuelta).findFirst();
    }

    /** Un precio por debajo del costo casi siempre es una presentación mal armada, y además no se podría vender. */
    private void guardarSinPerder(VarianteProducto variante) {
        varianteRepository.save(variante);
        BigDecimal costo = inventarioService.precioMinimo(variante);
        if (variante.getPrecioVentaPublico().compareTo(costo) >= 0) return;
        Producto producto = variante.getProducto();
        String detalle = esSuelta(variante) ? "" : ", porque trae " + variante.getFactorConversion().stripTrailingZeros().toPlainString()
                + " " + producto.getUnidadMedida().getNombre() + " de S/ " + producto.getPrecioCompra() + " cada uno";
        throw new IllegalArgumentException(variante.getNombreVariante() + " cuesta S/ " + costo + detalle
                + ". No se puede vender a S/ " + variante.getPrecioVentaPublico() + ".");
    }

    /** Por parte del nombre con su medida, con o sin espacios («500ml»), o por el código de barras completo. */
    @Override
    @Transactional(readOnly = true)
    public List<ProductoResponseDTO> buscarPorNombre(String termino) {
        return mapToDTO(productoRepository.buscar(termino.toLowerCase().replace(" ", ""), termino.trim()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductoResponseDTO> listarPaginado(Pageable pageable) {
        Page<Producto> pagina = productoRepository.findAll(pageable);
        return new PageImpl<>(mapToDTO(pagina.getContent()), pageable, pagina.getTotalElements());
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

    private void crearVariantePorDefecto(Producto producto, BigDecimal margen) {
        VarianteProducto variante = new VarianteProducto();
        variante.setProducto(producto);

        variante.setNombreVariante(producto.getUnidadMedida().getNombre());
        variante.setUnidadMedida(medidaDe(producto.getUnidadMedida()));
        variante.setPrecioVentaPublico(producto.getPrecioVenta());
        variante.setMargen(margen);
        variante.setFactorConversion(BigDecimal.ONE);

        variante.setStockMinimoAlerta(BigDecimal.valueOf(5));

        variante.setSePuedeAbrir(false);

        guardarSinPerder(variante);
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

    /** A granel no hay medida: el kilo suelto diría «50 KG» por el saco del que sale. */
    private static String medidaPara(UnidadMedida unidad, String medida) {
        return switch (medidaDe(unidad)) {
            case KG, LITRO, ML, METRO -> null;
            case UNIDAD, CAJA -> medida;
        };
    }

    private ProductoResponseDTO mapToDTO(Producto entidad) {
        return mapToDTO(List.of(entidad)).getFirst();
    }

    /** Trae de una vez las presentaciones, lotes y costos de todos: de uno en uno serían varias consultas por producto. */
    private List<ProductoResponseDTO> mapToDTO(List<Producto> productos) {
        List<VarianteProducto> variantes = varianteRepository.findByProductoIdInOrderById(productos.stream().map(Producto::getId).toList());
        Map<Long, List<VarianteProducto>> porProducto = variantes.stream().collect(Collectors.groupingBy(v -> v.getProducto().getId()));
        Map<Long, List<LoteProducto>> lotes = loteRepository.conStock(variantes.stream().map(VarianteProducto::getId).toList()).stream()
                .collect(Collectors.groupingBy(l -> l.getVariante().getId()));
        Map<Long, BigDecimal> minimos = inventarioService.preciosMinimos(variantes);
        return productos.stream().map(p -> mapToDTO(p, porProducto.getOrDefault(p.getId(), List.of()), lotes, minimos)).toList();
    }

    private ProductoResponseDTO mapToDTO(Producto entidad, List<VarianteProducto> variantes,
                                         Map<Long, List<LoteProducto>> lotes, Map<Long, BigDecimal> minimos) {
        ProductoResponseDTO dto = new ProductoResponseDTO();
        dto.setId(entidad.getId());
        dto.setNombre(entidad.nombreConMedida());
        dto.setNombreBase(entidad.getNombre());
        dto.setMedida(entidad.getMedida());
        dto.setDescripcion(entidad.getDescripcion());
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

        List<VarianteResponseDTO> variantesDTO = variantes.stream()
                .map(v -> mapVarianteToDTO(v, lotes.getOrDefault(v.getId(), List.of()), minimos.get(v.getId())))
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

    private VarianteResponseDTO mapVarianteToDTO(VarianteProducto v, List<LoteProducto> lotes, BigDecimal minimo) {
        VarianteResponseDTO dto = new VarianteResponseDTO();
        dto.setId(v.getId());
        String marca = v.getProducto().getMarca() != null ? " - " + v.getProducto().getMarca().getNombre() : "";
        dto.setNombreCompleto(v.getProducto().nombreConMedida() + marca + " (" + v.getNombreVariante() + ")");
        dto.setNombre(v.getNombreVariante());
        dto.setFactorConversion(v.getFactorConversion());
        dto.setStockMinimoAlerta(v.getStockMinimoAlerta());
        dto.setPrecioMayorista(v.getPrecioVentaMayorista());
        dto.setPrecioVenta(v.getPrecioVentaPublico());
        dto.setPrecioMinimo(minimo);
        dto.setMargen(v.getMargen());
        dto.setUnidad(v.getUnidadMedida());
        dto.setSePuedeAbrir(v.isSePuedeAbrir());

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