package com.agroveterinaria.gestion.security;

import lombok.Getter;
import org.springframework.security.core.AuthenticationException;

/** Demasiados intentos de ingreso: hay que esperar. */
@Getter
public class BloqueoException extends AuthenticationException {

    private final long segundos;

    public BloqueoException(long segundos) {
        super("Demasiados intentos fallidos. Espera un momento antes de volver a probar.");
        this.segundos = Math.max(1, segundos);
    }
}
