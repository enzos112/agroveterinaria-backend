package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.VarianteProducto.UnidadMedida;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class DetalleVentaResponseDTO {
    private Long id;
    private String nombreItem;
    private UnidadMedida unidad;
    private BigDecimal cantidad;
    private BigDecimal cantidadDevuelta;
    private BigDecimal precioUnitario;
    private BigDecimal subtotal; // sin lo devuelto
}