package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.PagoProveedor.MetodoPagoProveedor;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** El pago por adelantado de una orden de compra. fecha: el día que se pagó; null es hoy. */
public record PagoOrdenRequest(
        @NotNull(message = "El monto es obligatorio") @Positive(message = "El pago debe ser mayor a 0")
        @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo") BigDecimal monto,
        @NotNull(message = "Indica de dónde sale el dinero") MetodoPagoProveedor metodoPago,
        @PastOrPresent(message = "La fecha no puede ser futura") LocalDate fecha) {}
