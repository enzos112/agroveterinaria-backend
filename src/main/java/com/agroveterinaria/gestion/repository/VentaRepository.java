package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.Venta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface VentaRepository extends JpaRepository<Venta, Long> {

    @Query("SELECT COALESCE(SUM(v.totalVenta), 0) FROM Venta v WHERE v.fechaVenta >= :inicio AND v.fechaVenta <= :fin AND v.estado <> 'ANULADO'")
    BigDecimal sumarVentasEntre(@Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    @Query("SELECT COUNT(v) FROM Venta v WHERE v.fechaVenta >= :inicio AND v.fechaVenta <= :fin AND v.estado <> 'ANULADO'")
    long countByFechaBetween(@Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    Page<Venta> findByFechaVentaBetween(LocalDateTime inicio, LocalDateTime fin, Pageable pageable);

    List<Venta> findByClienteIdAndEstadoOrderByIdAsc(Long clienteId, Venta.EstadoVenta estado);

    @Query("SELECT v FROM Venta v LEFT JOIN FETCH v.cliente WHERE v.fechaVenta >= :inicio AND v.fechaVenta < :fin ORDER BY v.fechaVenta, v.id")
    List<Venta> entre(LocalDateTime inicio, LocalDateTime fin);

    @Query("SELECT COALESCE(SUM(v.montoDescuentoGlobal), 0) FROM Venta v WHERE v.fechaVenta >= :inicio AND v.fechaVenta < :fin "
            + "AND v.estado <> com.agroveterinaria.gestion.model.Venta.EstadoVenta.ANULADO")
    BigDecimal sumarDescuentos(LocalDateTime inicio, LocalDateTime fin);

    @Query("SELECT v FROM Venta v JOIN FETCH v.cliente c WHERE v.estado = 'PENDIENTE_PAGO' ORDER BY c.nombreCompleto, c.id, v.fechaVenta, v.id")
    List<Venta> porCobrar();
}
