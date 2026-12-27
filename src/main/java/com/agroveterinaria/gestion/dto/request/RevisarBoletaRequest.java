package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Sin renglones: se borra lo leído y la compra vuelve a compararse solo con la orden. */
public record RevisarBoletaRequest(@NotNull(message = "Faltan los productos de la boleta") @Valid List<@NotNull LineaBoletaRequest> lineas) {}
