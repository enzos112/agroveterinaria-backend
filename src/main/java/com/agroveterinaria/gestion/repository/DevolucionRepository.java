package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.Devolucion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface DevolucionRepository extends JpaRepository<Devolucion, Long> {

    /** De las ventas de esas fechas, aunque la devolución sea posterior. */
    @Query("SELECT d FROM Devolucion d JOIN FETCH d.detalle JOIN d.venta v WHERE v.fechaVenta >= :inicio AND v.fechaVenta < :fin ORDER BY d.fecha, d.id")
    List<Devolucion> deVentasEntre(LocalDateTime inicio, LocalDateTime fin);
}
