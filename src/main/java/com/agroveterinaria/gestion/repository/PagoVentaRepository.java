package com.agroveterinaria.gestion.repository;

import java.time.LocalDateTime;
import com.agroveterinaria.gestion.model.PagoVenta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.math.BigDecimal;
import java.util.List;

public interface PagoVentaRepository extends JpaRepository<PagoVenta, Long> {
    List<PagoVenta> findByVentaId(Long ventaId);

    @Query("SELECT COALESCE(SUM(p.monto), 0) FROM PagoVenta p WHERE p.venta.id = :ventaId")
    BigDecimal sumarPagado(Long ventaId);

    @Query("SELECT p FROM PagoVenta p JOIN p.venta v WHERE v.fechaVenta >= :inicio AND v.fechaVenta < :fin")
    List<PagoVenta> deVentasEntre(LocalDateTime inicio, LocalDateTime fin);

    /** Pares de venta por cobrar y lo que ya se pagó de ella. */
    @Query("SELECT p.venta.id, SUM(p.monto) FROM PagoVenta p WHERE p.venta.estado = 'PENDIENTE_PAGO' GROUP BY p.venta.id")
    List<Object[]> pagadoDeLoPorCobrar();
}
