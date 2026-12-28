package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.CambioPrecio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface CambioPrecioRepository extends JpaRepository<CambioPrecio, Long> {

    @Query("SELECT c FROM CambioPrecio c WHERE c.id IN (SELECT MAX(u.id) FROM CambioPrecio u WHERE u.variante.id IN :varianteIds GROUP BY u.variante.id)")
    List<CambioPrecio> ultimos(Collection<Long> varianteIds);

    List<CambioPrecio> findByVarianteIdOrderById(Long varianteId);
}
