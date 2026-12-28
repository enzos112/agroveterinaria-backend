package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.VarianteProducto.UnidadMedida;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class DetalleVentaResponseDTO {
    private Long id;
    private String nombreItem;
    private String descripcion; // para el comprobante: sin «(KILOGRAMOS)», que ya va junto a la cantidad
    private UnidadMedida unidad;
    private BigDecimal cantidad;
    private BigDecimal cantidadDevuelta;
    private BigDecimal precioUnitario;
    private BigDecimal precioLista; // el normal, sin rebaja; vacío en ventas antiguas
    private BigDecimal descuento;
    private BigDecimal subtotal; // sin lo devuelto
}