package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.model.Producto; // Importar Producto
import com.agroveterinaria.gestion.repository.VarianteProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/variantes")
@RequiredArgsConstructor
public class VarianteController {

    private final VarianteProductoRepository varianteRepository;

    @GetMapping("/buscar")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> buscarParaCompra(@RequestParam(required = false) String term) {
        return varianteRepository.findAllByOrderById().stream()
                .map(v -> {
                    Map<String, Object> map = new HashMap<>();

                    Producto padre = v.getProducto();

                    map.put("id", v.getId());
                    map.put("factorConversion", v.getFactorConversion());
                    map.put("precioVenta", v.getPrecioVentaPublico());
                    map.put("tieneVencimiento", padre != null && padre.isTieneVencimiento());

                    String nombreProd = (padre != null) ? padre.getNombre() : "Sin Nombre";
                    String nombreVar = (v.getNombreVariante() != null) ? v.getNombreVariante() : "";
                    map.put("nombreCompleto", nombreProd + " - " + nombreVar);

                    if (padre != null) {
                        map.put("codigoBarra", padre.getCodigoBarras() != null ? padre.getCodigoBarras() : "");

                        map.put("precioCompra", padre.getPrecioCompra() != null ? padre.getPrecioCompra() : BigDecimal.ZERO);
                    } else {
                        map.put("codigoBarra", "");
                        map.put("precioCompra", BigDecimal.ZERO);
                    }

                    return map;
                })
                .collect(Collectors.toList());
    }
}