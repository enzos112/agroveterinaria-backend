package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class VenderSueltoDTO {

    @NotNull(message = "Falta qué trae dentro")
    private Long unidadMedidaId;

    @NotNull(message = "Falta cuánto trae")
    @DecimalMin(value = "1", inclusive = false, message = "Debe traer más de 1")
    private BigDecimal contenido;

    @NotNull(message = "El precio de venta es obligatorio")
    @DecimalMin(value = "0.10", message = "El precio de venta debe ser desde 0.10")
    private BigDecimal precioVenta;
}
