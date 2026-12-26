package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.VarianteProducto.UnidadMedida;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class VarianteResponseDTO {
    private Long id;
    private String nombre;
    private String nombreCompleto;
    private BigDecimal factorConversion; // cuánto trae, en unidad base
    private BigDecimal precioVenta;
    private BigDecimal precioMayorista;
    private BigDecimal precioMinimo;
    private BigDecimal stockMinimoAlerta;
    private BigDecimal stockActual; // lo que se puede vender: no cuenta lo vencido
    private BigDecimal stockVencido;
    private UnidadMedida unidad;
    private boolean sePuedeAbrir;
    private boolean stockBajo;
    private LocalDate fechaVencimientoMasProxima;
    private List<LoteResponseDTO> lotes;
}