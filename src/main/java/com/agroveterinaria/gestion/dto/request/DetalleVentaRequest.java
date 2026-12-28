package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.DetalleVenta.TipoItem;
import com.agroveterinaria.gestion.model.DetalleVenta.TipoPrecio;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class DetalleVentaRequest {
    // Uno de los dos debe tener valor
    private Long varianteId;
    private Long servicioId;

    /** Lo vencido se vende solo si se pide así, nunca mezclado con lo vigente. */
    private boolean vencido;

    @NotNull(message = "El tipo de item es obligatorio (PRODUCTO o SERVICIO)")
    private TipoItem tipoItem;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo en la cantidad")
    private BigDecimal cantidad;

    @NotNull(message = "El precio es obligatorio")
    @PositiveOrZero(message = "El precio no puede ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo en el precio")
    private BigDecimal precioUnitarioPactado;

    @NotNull(message = "El tipo de precio es obligatorio")
    private TipoPrecio tipoPrecio;
}