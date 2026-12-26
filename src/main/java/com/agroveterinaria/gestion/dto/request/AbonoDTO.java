package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.PagoVenta.MetodoPago;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AbonoDTO {

    @NotNull(message = "El monto es obligatorio")
    @Positive(message = "El abono debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal monto;

    @NotNull(message = "El método de pago es obligatorio")
    private MetodoPago metodoPago;
}
