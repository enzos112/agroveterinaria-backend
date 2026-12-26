package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.PagoVenta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.math.BigDecimal;
import java.util.List;

public interface PagoVentaRepository extends JpaRepository<PagoVenta, Long> {
    List<PagoVenta> findByVentaId(Long ventaId);

    @Query("SELECT COALESCE(SUM(p.monto), 0) FROM PagoVenta p WHERE p.venta.id = :ventaId")
    BigDecimal sumarPagado(Long ventaId);
}