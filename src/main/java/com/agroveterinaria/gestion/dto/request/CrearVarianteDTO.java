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

    @NotNull
    @DecimalMin(value = "0.10", message = "El precio de venta debe ser mayor a 0.10")
    private BigDecimal precioVentaPublico;

    @PositiveOrZero
    private BigDecimal precioVentaMayorista;

    private boolean sePuedeAbrir;

    @NotNull(message = "Falta cuánto trae")
    @Positive(message = "El factor de conversión debe ser positivo")
    private BigDecimal factorConversion;

    @NotNull
    @PositiveOrZero
    private BigDecimal stockMinimoAlerta;
}