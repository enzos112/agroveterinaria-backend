package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.Producto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    @EntityGraph(attributePaths = {"categoria", "marca", "unidadMedida", "proveedor"})
    @Query("SELECT p FROM Producto p WHERE LOCATE(:nombre, LOWER(REPLACE(CONCAT(p.nombre, COALESCE(p.medida, '')), ' ', ''))) > 0 " +
            "OR p.codigoBarras = :codigoBarras ORDER BY p.nombre, p.medida, p.id")
    List<Producto> buscar(@Param("nombre") String nombreSinEspacios, @Param("codigoBarras") String codigoBarras);

    @Override
    @EntityGraph(attributePaths = {"categoria", "marca", "unidadMedida", "proveedor"})
    Page<Producto> findAll(Pageable pageable);
}
