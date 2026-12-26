package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    List<Producto> findByNombreContainingIgnoreCase(String termino);

    @Query("SELECT p FROM Producto p WHERE LOWER(p.nombre) LIKE LOWER(CONCAT('%', :termino, '%')) OR LOWER(p.marca.nombre) LIKE LOWER(CONCAT('%', :termino, '%'))")
    List<Producto> buscarPorNombreOMarca(@Param("termino") String termino);

    boolean existsByNombreAndMarcaIdAndUnidadMedidaId(String nombre, Long marcaId, Long unidadId);

    boolean existsByNombreAndMarcaIdAndUnidadMedidaIdAndIdNot(String nombre, Long marcaId, Long unidadId, Long id);
}