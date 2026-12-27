package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.Producto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    @EntityGraph(attributePaths = {"categoria", "marca", "unidadMedida", "proveedor"})
    List<Producto> findByNombreContainingIgnoreCaseOrCodigoBarrasOrderByNombreAscIdAsc(String nombre, String codigoBarras);

    @Override
    @EntityGraph(attributePaths = {"categoria", "marca", "unidadMedida", "proveedor"})
    Page<Producto> findAll(Pageable pageable);
}
