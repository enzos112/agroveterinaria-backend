package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.DetalleCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface DetalleCompraRepository extends JpaRepository<DetalleCompra, Long> {

    /** Lo que costó cada presentación en su última compra. */
    @Query("SELECT d.variante.id AS varianteId, d.costoUnitario AS costo FROM DetalleCompra d " +
            "WHERE d.id IN (SELECT MAX(u.id) FROM DetalleCompra u WHERE u.variante.id IN :varianteIds GROUP BY u.variante.id)")
    List<UltimoCosto> ultimosCostos(Collection<Long> varianteIds);

    interface UltimoCosto {
        Long getVarianteId();
        BigDecimal getCosto();
    }

    @Query("SELECT d FROM DetalleCompra d WHERE d.compra.fechaCompra BETWEEN :desde AND :hasta ORDER BY d.compra.fechaCompra, d.compra.id, d.id")
    List<DetalleCompra> deComprasEntre(LocalDate desde, LocalDate hasta);
}
