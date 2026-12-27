package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class RegistrarVentaDTO {

    private Long clienteId;

    @NotNull(message = "El monto total es obligatorio")
    @PositiveOrZero(message = "El monto total no puede ser negativo")
    private BigDecimal montoTotal;

    @PositiveOrZero(message = "El descuento no puede ser negativo")
    private BigDecimal descuentoGlobal;

    @NotEmpty(message = "La venta debe tener al menos un producto o servicio")
    @Valid
    private List<DetalleVentaRequest> detalles;

    @NotNull(message = "Faltan los pagos") // vacío si toda la venta es fiada
    @Valid
    private List<PagoVentaRequest> pagos;
}