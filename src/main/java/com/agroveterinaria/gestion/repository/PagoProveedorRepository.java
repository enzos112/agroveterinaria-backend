package com.agroveterinaria.gestion.repository;

import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Query;
import com.agroveterinaria.gestion.model.PagoProveedor;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PagoProveedorRepository extends JpaRepository<PagoProveedor, Long> {
    List<PagoProveedor> findByCompraId(Long compraId);

    @Query("SELECT p FROM PagoProveedor p JOIN FETCH p.compra c JOIN FETCH c.proveedor " +
            "WHERE p.fechaAnulacion IS NULL AND p.fechaPago >= :inicio AND p.fechaPago < :fin ORDER BY p.fechaPago, p.id")
    List<PagoProveedor> vigentesEntre(LocalDateTime inicio, LocalDateTime fin);
}
