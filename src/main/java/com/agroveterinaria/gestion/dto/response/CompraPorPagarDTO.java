package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.Compra;

import java.math.BigDecimal;
import java.util.List;

/** Una compra que todavía se debe, con lo que trajo. ordenId null: se compró sin orden. */
public record CompraPorPagarDTO(Compra compra, Long ordenId, List<Linea> productos) {

    public record Linea(Long id, String producto, String presentacion, BigDecimal cantidad, BigDecimal costo) {}
}
