package com.agroveterinaria.gestion.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.Duration;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "usuarios")
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(unique = true, nullable = false, length = 50)
    private String nombreUsuario;

    @NotBlank
    @Column(nullable = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String contrasena;

    @Column(nullable = false, length = 100)
    private String nombreCompleto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Rol rol; // Enum: ADMIN, VENDEDOR

    private boolean activo = true;

    @JsonIgnore
    private int intentosFallidos;

    @JsonIgnore
    private LocalDateTime ultimoFallo;

    @JsonIgnore
    private LocalDateTime bloqueadoHasta;

    /** Cuatro errores libres; desde el quinto, cada uno bloquea más tiempo. */
    private static final int ERRORES_LIBRES = 4;
    private static final int[] MINUTOS_BLOQUEO = {1, 5, 15, 30};

    public void anotarFallo() {
        LocalDateTime ahora = LocalDateTime.now();
        if (ultimoFallo != null && ultimoFallo.isBefore(ahora.minusDays(1))) intentosFallidos = 0;
        intentosFallidos++;
        ultimoFallo = ahora;
        if (intentosFallidos > ERRORES_LIBRES) {
            int paso = Math.min(intentosFallidos - ERRORES_LIBRES, MINUTOS_BLOQUEO.length) - 1;
            bloqueadoHasta = ahora.plusMinutes(MINUTOS_BLOQUEO[paso]);
        }
    }

    public void olvidarFallos() {
        intentosFallidos = 0;
        ultimoFallo = null;
        bloqueadoHasta = null;
    }

    /** 0 si puede intentar. */
    public long segundosBloqueado() {
        if (bloqueadoHasta == null) return 0;
        long ms = Duration.between(LocalDateTime.now(), bloqueadoHasta).toMillis();
        return ms <= 0 ? 0 : (ms + 999) / 1000;
    }

    public enum Rol {
        ADMIN, VENDEDOR
    }
}