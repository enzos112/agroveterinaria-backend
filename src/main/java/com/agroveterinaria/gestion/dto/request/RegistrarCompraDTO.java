package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.Compra;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class RegistrarCompraDTO {
    @NotNull(message = "El proveedor es obligatorio")
    private Long proveedorId;

    private String numeroDocumento;

    @NotNull(message = "La fecha es obligatoria")
    private LocalDate fechaCompra;

    private BigDecimal costoFlete = BigDecimal.ZERO;

    private BigDecimal montoPagado = BigDecimal.ZERO;

    private Compra.MetodoPago metodoPago;

    /** El efectivo que se paga ahora sale de la caja abierta. */
    private boolean saleDeCaja;

    @NotEmpty(message = "La compra debe tener al menos un producto")
    @Valid
    private List<DetalleCompraRequest> detalles;
}