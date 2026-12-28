package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.Compra;
import com.agroveterinaria.gestion.model.Gasto;
import com.agroveterinaria.gestion.model.Gasto.CategoriaGasto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** compraId: es el flete de esa compra, no un gasto registrado a mano. No tiene hora ni sale de los gastos de la caja. */
public record GastoDTO(Long id, Long compraId, String descripcion, BigDecimal monto, LocalDateTime fecha, CategoriaGasto categoria) {

    public static GastoDTO de(Gasto g) {
        return new GastoDTO(g.getId(), null, g.getDescripcion(), g.getMonto(), g.getFecha(), g.getCategoria());
    }

    public static GastoDTO flete(Compra c) {
        return new GastoDTO(null, c.getId(), "Flete de la compra N.º " + c.getId(), c.getCostoFlete(), c.getFechaCompra().atStartOfDay(), CategoriaGasto.TRANSPORTE);
    }
}
