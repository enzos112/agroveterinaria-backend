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

    /** Efectivo de esta caja que se fue en pagos a proveedores. Vacío en las cajas anteriores a este dato. */
    @Column(precision = 10, scale = 2)
    private BigDecimal pagadoProveedores;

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

    /** TRUE solo mientras está abierta y vacío al cerrar: por ser único, la base no admite dos cajas abiertas. */
    @JsonIgnore
    @Column(unique = true)
    private Boolean abierta;

    @PrePersist
    @PreUpdate
    void marcarAbierta() {
        abierta = estado == EstadoCaja.ABIERTA ? true : null;
    }

    /** El efectivo va al cajón; todo lo demás, al saldo digital. */
    public void cobrar(PagoVenta.MetodoPago metodo, BigDecimal monto) {
        if (metodo == PagoVenta.MetodoPago.EFECTIVO) {
            saldoEsperadoEfectivo = saldoEsperadoEfectivo.add(monto);
        } else {
            saldoEsperadoDigital = saldoEsperadoDigital.add(monto);
        }
    }

    /** Sale por el mismo medio por el que entró. */
    public void devolver(PagoVenta.MetodoPago metodo, BigDecimal monto) {
        if (metodo == PagoVenta.MetodoPago.EFECTIVO && saldoEsperadoEfectivo.compareTo(monto) < 0) {
            throw new IllegalArgumentException("No alcanza el efectivo de la caja para devolver: hay S/ " + saldoEsperadoEfectivo + ".");
        }
        cobrar(metodo, monto.negate());
    }

    public void pagarProveedor(BigDecimal monto) {
        if (saldoEsperadoEfectivo.compareTo(monto) < 0) {
            throw new IllegalArgumentException("No alcanza el efectivo de la caja: hay S/ " + saldoEsperadoEfectivo + ".");
        }
        saldoEsperadoEfectivo = saldoEsperadoEfectivo.subtract(monto);
        pagadoProveedores = pagadoProveedores == null ? monto : pagadoProveedores.add(monto);
    }

    public void anularPagoProveedor(BigDecimal monto) {
        saldoEsperadoEfectivo = saldoEsperadoEfectivo.add(monto);
        pagadoProveedores = pagadoProveedores.subtract(monto);
    }

    public enum EstadoCaja {
        ABIERTA, CERRADA
    }
}