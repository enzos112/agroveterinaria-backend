package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Rastro de cada cambio de stock hecho a mano: quién, cuándo, cuánto y por qué. */
@Data
@Entity
@Table(name = "ajustes_stock")
public class AjusteStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "lote_id", nullable = false)
    private LoteProducto lote;

    /** Lo que cambió: positivo si entró, negativo si salió. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidad;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Motivo motivo;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDateTime fecha;

    public enum Motivo {
        INGRESO, CONTEO, MERMA, PERDIDA, VENCIDO
    }
}
