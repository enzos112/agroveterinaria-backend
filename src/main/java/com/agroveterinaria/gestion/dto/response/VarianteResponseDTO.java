package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.VarianteProducto.UnidadMedida;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class VarianteResponseDTO {
    private Long id;
    private String nombreCompleto;
    private BigDecimal precioVenta;
    private BigDecimal precioMinimo;
    private BigDecimal stockActual; // lo que se puede vender: no cuenta lo vencido
    private BigDecimal stockVencido;
    private UnidadMedida unidad;
    private boolean sePuedeAbrir;
    private boolean stockBajo;
    private LocalDate fechaVencimientoMasProxima;
    private List<LoteResponseDTO> lotes;
}