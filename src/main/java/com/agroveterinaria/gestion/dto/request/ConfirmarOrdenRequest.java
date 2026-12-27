package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

/** Cantidad 0: el proveedor no tiene ese producto. */
public record ConfirmarOrdenRequest(@NotEmpty(message = "Faltan las cantidades") @Valid List<OrdenCompraRequest.@NotNull Linea> detalles) {}
