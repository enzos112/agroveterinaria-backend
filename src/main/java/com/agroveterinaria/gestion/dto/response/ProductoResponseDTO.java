package com.agroveterinaria.gestion.dto.response;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;


@Data
public class ProductoResponseDTO {
    private Long id;
    private String nombre; // con la medida, para mostrar
    private String nombreBase; // sin la medida, para editar
    private String medida;
    private String descripcion;
    private String categoria;
    private String marca;
    private boolean tieneVencimiento;

    private BigDecimal precioVenta;
    private BigDecimal precioCompra;
    private BigDecimal stock;
    private Integer stockMinimo;

    private Long unidadMedidaId;
    private String unidadMedida;
    private Long proveedorId;
    private String codigoBarras;

    private List<VarianteResponseDTO> presentaciones;
}