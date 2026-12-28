package com.agroveterinaria.gestion.repository;

import java.math.BigDecimal;
import java.util.List;
import java.time.LocalDateTime;
import com.agroveterinaria.gestion.model.ArqueoCaja;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ArqueoCajaRepository extends JpaRepository<ArqueoCaja, Long> {
    Optional<ArqueoCaja> findByEstado(ArqueoCaja.EstadoCaja estado);

    /** Al anular un pago hecho con la caja. El efectivo de una caja ya cerrada se contó al cerrarla: sumarlo a la de hoy la descuadraría. */
    default void devolverPagoProveedor(LocalDateTime fechaPago, BigDecimal monto) {
        findByEstado(ArqueoCaja.EstadoCaja.ABIERTA).filter(caja -> !fechaPago.isBefore(caja.getFechaApertura()))
                .ifPresent(caja -> caja.anularPagoProveedor(monto));
    }

    List<ArqueoCaja> findByFechaAperturaGreaterThanEqualAndFechaAperturaLessThanOrderByFechaApertura(LocalDateTime inicio, LocalDateTime fin);
}
