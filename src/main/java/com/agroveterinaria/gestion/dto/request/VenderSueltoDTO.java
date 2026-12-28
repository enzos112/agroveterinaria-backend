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
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal contenido;

    @NotNull(message = "El precio de venta es obligatorio")
    @DecimalMin(value = "0.10", message = "El precio de venta debe ser desde 0.10")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal precioVenta;

    /** Cuánto se quiere ganar sobre el costo, en %. */
    @PositiveOrZero(message = "La ganancia no puede ser negativa")
    @Digits(integer = 4, fraction = 2, message = "Escribe una ganancia de hasta 9999%")
    private BigDecimal margen;
}
