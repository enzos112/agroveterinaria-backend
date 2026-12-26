package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CrearProductoDTO {
    @NotBlank(message = "El nombre del producto es obligatorio")
    @Size(min = 3, max = 100)
    private String nombre;

    private String descripcion;

    @NotNull(message = "Debe indicar si tiene vencimiento")
    private Boolean tieneVencimiento;

    @NotNull(message = "La categoría es obligatoria")
    private Long categoriaId;

    @NotNull(message = "La marca es obligatoria")
    private Long marcaId;

    @NotNull(message = "La unidad es obligatoria")
    private Long unidadMedidaId;

    private Long proveedorId;

    @NotNull(message = "Precio Compra obligatorio")
    @DecimalMin(value = "0.0", inclusive = false)
    private BigDecimal precioCompra;

    @NotNull(message = "Precio Venta obligatorio")
    @DecimalMin(value = "0.0", inclusive = false)
    private BigDecimal precioVenta;

    @Min(value = 0)
    private Integer stockMinimo = 5;

    private String codigoBarras;

    /** Solo al crear: si llega en saco o caja y además se vende suelto. Los precios de arriba son de lo suelto. */
    @Valid
    private EnvaseDTO envase;
}