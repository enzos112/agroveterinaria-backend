package com.agroveterinaria.gestion.dto.response;

import java.math.BigDecimal;
import java.util.List;

/** preciosBajos: presentaciones de lo comprado que, con el nuevo costo, ya no se pueden vender a su precio. */
public record CompraRegistradaDTO(Long id, List<PrecioBajo> preciosBajos) {

    public record PrecioBajo(Long varianteId, String nombre, BigDecimal precioVenta, BigDecimal costo) {
    }
}
