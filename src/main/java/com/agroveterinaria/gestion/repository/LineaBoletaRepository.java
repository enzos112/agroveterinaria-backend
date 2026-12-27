package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.LineaBoleta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface LineaBoletaRepository extends JpaRepository<LineaBoleta, Long> {

    @Query("SELECT l FROM LineaBoleta l LEFT JOIN FETCH l.variante v LEFT JOIN FETCH v.producto WHERE l.compra.id = :compraId ORDER BY l.id")
    List<LineaBoleta> deCompra(Long compraId);

    @Modifying
    @Query("DELETE FROM LineaBoleta l WHERE l.compra.id = :compraId")
    void borrarDeCompra(Long compraId);
}
