package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class CrearVarianteDTO {
    @NotNull(message = "El ID del producto padre es obligatorio")
    private Long productoId;

    @NotBlank(message = "El nombre de la presentación es obligatorio (Ej: Saco 50kg)")
    private String nombreVariante;

    @NotNull(message = "El precio de venta es obligatorio")
    @DecimalMin(value = "0.10", message = "El precio de venta debe ser mayor a 0.10")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal precioVentaPublico;

    @PositiveOrZero(message = "El precio por mayor no puede ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal precioVentaMayorista;

    /** Cuánto se quiere ganar sobre el costo, en %. */
    @PositiveOrZero(message = "La ganancia no puede ser negativa")
    @Digits(integer = 4, fraction = 2, message = "Escribe una ganancia de hasta 9999%")
    private BigDecimal margen;

    private boolean sePuedeAbrir;

    @NotNull(message = "Falta cuánto trae")
    @Positive(message = "El factor de conversión debe ser positivo")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal factorConversion;

    @NotNull(message = "El stock mínimo es obligatorio")
    @PositiveOrZero(message = "El stock mínimo no puede ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal stockMinimoAlerta;
}