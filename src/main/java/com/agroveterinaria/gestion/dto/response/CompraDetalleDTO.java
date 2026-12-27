package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.Compra;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Una compra con sus productos, frente a lo que se pidió y a lo que dice la boleta del proveedor. */
public record CompraDetalleDTO(Compra compra, Long ordenId, String boleta, LocalDateTime fechaBoleta, List<Linea> lineas,
                               List<Fila> comparacion, BigDecimal porReclamar) {

    /** Un renglón de la boleta. varianteId null: no corresponde a ningún producto. */
    public record Linea(Long id, String texto, BigDecimal cantidad, BigDecimal precio, Long varianteId, String producto) {}

    /** estado null: no hay con qué comparar. diferencia: cuánto faltó o llegó de más. recibido no cuenta la bonificación. */
    public record Fila(Long varianteId, String producto, String presentacion, BigDecimal pedido, BigDecimal boleta, BigDecimal recibido,
                       BigDecimal bonificacion, BigDecimal costo, BigDecimal precioBoleta, boolean precioDistinto, String estado, BigDecimal diferencia) {}
}
