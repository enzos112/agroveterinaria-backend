package com.agroveterinaria.gestion.repository;

import java.util.List;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Query;
import com.agroveterinaria.gestion.model.AjusteStock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AjusteStockRepository extends JpaRepository<AjusteStock, Long> {

    @Query("SELECT a FROM AjusteStock a JOIN FETCH a.lote WHERE a.fecha >= :inicio AND a.fecha < :fin ORDER BY a.fecha, a.id")
    List<AjusteStock> entre(LocalDateTime inicio, LocalDateTime fin);
}
