package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

/** El saco o la caja en que llega un producto que también se vende suelto. */
@Data
public class EnvaseDTO {

    @NotBlank(message = "Falta el nombre del saco o la caja")
    @Size(max = 100, message = "El nombre puede tener 100 letras como máximo")
    private String nombre;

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
