package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.AgregarStockLoteDTO;
import com.agroveterinaria.gestion.dto.request.CorregirLoteDTO;
import com.agroveterinaria.gestion.model.DetalleVenta;
import com.agroveterinaria.gestion.model.LoteProducto;
import com.agroveterinaria.gestion.model.Producto;
import com.agroveterinaria.gestion.model.VarianteProducto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Único lugar que mueve stock. Cada lote cuenta unidades de su presentación: sacos cerrados o kilos sueltos. */
public interface InventarioService {
    LoteProducto ingresar(VarianteProducto variante, BigDecimal cantidad, LocalDate fechaVencimiento, LocalDate fechaIngreso);
    void vender(DetalleVenta detalle);
    void devolver(DetalleVenta detalle, BigDecimal cantidad);
    BigDecimal precioMinimo(VarianteProducto variante);
    void actualizarTotal(Producto producto);
    Producto abrirUnidad(Long varianteId);
    Producto agregarLote(AgregarStockLoteDTO dto);
    Producto corregirLote(Long loteId, CorregirLoteDTO dto);
}
