package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.AjusteStock.Motivo;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CorregirLoteDTO {

    @NotNull(message = "Escribe cuánto hay en realidad")
    @PositiveOrZero(message = "La cantidad no puede ser negativa")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal cantidadReal;

    /** Lo que mostraba la pantalla: si cambió mientras tanto, la corrección se rechaza. */
    @NotNull(message = "Falta la cantidad que mostraba la pantalla")
    private BigDecimal cantidadVista;

    @NotNull(message = "El motivo es obligatorio")
    private Motivo motivo;
}
