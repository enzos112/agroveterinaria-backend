package com.agroveterinaria.gestion.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "arqueos_caja")
public class ArqueoCaja {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dos operaciones a la vez no pueden pisarse el saldo: la segunda falla. */
    @Version
    @JsonIgnore
    private long version;

    @NotNull
    private LocalDateTime fechaApertura;

    private LocalDateTime fechaCierre;

    @NotNull
    @PositiveOrZero
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal saldoInicialEfectivo;

    @Column(precision = 10, scale = 2)
    private BigDecimal saldoEsperadoEfectivo;

    @Column(precision = 10, scale = 2)
    private BigDecimal saldoEsperadoDigital;

    @PositiveOrZero
    @Column(precision = 10, scale = 2)
    private BigDecimal saldoRealEfectivo;

    @Column(precision = 10, scale = 2)
    private BigDecimal diferencia;

    @Column(columnDefinition = "TEXT")
    private String justificacionDiferencia;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoCaja estado;

    /** El efectivo va al cajón; todo lo demás, al saldo digital. */
    public void cobrar(PagoVenta.MetodoPago metodo, BigDecimal monto) {
        if (metodo == PagoVenta.MetodoPago.EFECTIVO) {
            saldoEsperadoEfectivo = saldoEsperadoEfectivo.add(monto);
        } else {
            saldoEsperadoDigital = saldoEsperadoDigital.add(monto);
        }
    }

    public enum EstadoCaja {
        ABIERTA, CERRADA
    }
}