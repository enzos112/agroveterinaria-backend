package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CrearProductoDTO {
    @NotBlank(message = "El nombre del producto es obligatorio")
    @Size(min = 3, max = 100, message = "El nombre del producto debe tener entre 3 y 100 letras")
    private String nombre;

    /** Las mismas unidades que MEDIDAS en el front. */
    @Pattern(regexp = "(?!0+(\\.0+)? )\\d{1,6}(\\.\\d{1,2})? (ML|L|CC|G|KG|MG|DOSIS|TABLETAS)", message = "Escribe la medida con su unidad. Ejemplo: 500 ML")
    private String medida;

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
    @DecimalMin(value = "0.0", inclusive = false, message = "El precio de compra debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal precioCompra;

    @NotNull(message = "Precio Venta obligatorio")
    @DecimalMin(value = "0.0", inclusive = false, message = "El precio de venta debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal precioVenta;

    /** Cuánto se quiere ganar sobre el costo, en %. */
    @PositiveOrZero(message = "La ganancia no puede ser negativa")
    @Digits(integer = 4, fraction = 2, message = "Escribe una ganancia de hasta 9999%")
    private BigDecimal margen;

    @Min(value = 0, message = "El stock mínimo no puede ser negativo")
    private Integer stockMinimo = 5;

    private String codigoBarras;

    /** Solo al crear: si llega en saco o caja y además se vende suelto. Los precios de arriba son de lo suelto. */
    @Valid
    private EnvaseDTO envase;
}