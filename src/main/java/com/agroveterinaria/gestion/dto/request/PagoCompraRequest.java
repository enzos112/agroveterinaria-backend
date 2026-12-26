package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.PagoProveedor.MetodoPagoProveedor;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class PagoCompraRequest {
    @NotNull(message = "El monto es obligatorio")
    @Positive(message = "El pago debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal monto;

    @NotNull(message = "Indica de dónde sale el dinero")
    private MetodoPagoProveedor metodoPago;
}