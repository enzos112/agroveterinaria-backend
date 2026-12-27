package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.Sesion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;

public interface SesionRepository extends JpaRepository<Sesion, Long> {

    Optional<Sesion> findByTokenHash(String tokenHash);

    boolean existsByIdAndUsuarioNombreUsuarioAndVenceAfter(Long id, String nombreUsuario, LocalDateTime ahora);

    /** Devuelve 0 si la cerraron justo antes: así una renovación tardía no la revive. */
    @Modifying
    @Query("update Sesion s set s.renovada = :ahora where s.id = :id")
    int renovar(Long id, LocalDateTime ahora);

    @Modifying
    @Query("delete from Sesion s where s.tokenHash = :tokenHash")
    void borrar(String tokenHash);

    @Modifying
    @Query("delete from Sesion s where s.usuario.id = :usuarioId")
    void borrarTodas(Long usuarioId);

    @Modifying
    @Query("delete from Sesion s where s.usuario.id = :usuarioId and s.id <> :actual")
    void borrarOtras(Long usuarioId, Long actual);

    @Modifying
    @Query("delete from Sesion s where s.vence < :ahora or s.renovada < :limite")
    void borrarVencidas(LocalDateTime ahora, LocalDateTime limite);
}
