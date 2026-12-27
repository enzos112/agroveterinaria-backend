package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/** Un ingreso en un equipo. Borrar la fila cierra esa sesión al instante. */
@Data
@Entity
@Table(name = "sesiones")
public class Sesion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** SHA-256 de la cookie: quien lea la base no puede usarla para entrar. */
    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDateTime renovada;

    @Column(nullable = false)
    private LocalDateTime vence;
}
