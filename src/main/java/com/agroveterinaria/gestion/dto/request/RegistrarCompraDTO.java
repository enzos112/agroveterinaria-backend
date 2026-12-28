package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.Compra;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Data
public class RegistrarCompraDTO {
    @NotNull(message = "El proveedor es obligatorio")
    private Long proveedorId;

    /** Opcional: la orden confirmada con la que se pidió esta mercadería. */
    private Long ordenId;

    @Size(max = 50, message = "Usa 50 letras como máximo")
    private String numeroDocumento;

    @NotNull(message = "La fecha es obligatoria")
    @PastOrPresent(message = "La fecha no puede ser futura")
    private LocalDate fechaCompra;

    @PositiveOrZero(message = "El flete no puede ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal costoFlete = BigDecimal.ZERO;

    /** Admite más de 2 decimales: al pagar todo, la pantalla manda el total sin redondear. */
    @PositiveOrZero(message = "El pago no puede ser negativo")
    private BigDecimal montoPagado = BigDecimal.ZERO;

    private Compra.MetodoPago metodoPago;

    /** El efectivo que se paga ahora sale de la caja abierta. */
    private boolean saleDeCaja;

    /** El flete se pagó con el efectivo de la caja abierta. */
    private boolean fleteDeCaja;

    /** Opcional: nuevos precios de venta al público, por presentación. Pueden ser de otras presentaciones de los productos comprados. */
    private Map<Long, @NotNull @Positive(message = "El precio de venta debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo") BigDecimal> precios = Map.of();

    @NotEmpty(message = "La compra debe tener al menos un producto")
    @Valid
    private List<DetalleCompraRequest> detalles;
}