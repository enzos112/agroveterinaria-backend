package com.agroveterinaria.gestion.security;

import com.agroveterinaria.gestion.dto.response.LoginResponseDTO;
import com.agroveterinaria.gestion.model.Sesion;
import com.agroveterinaria.gestion.model.Usuario;
import com.agroveterinaria.gestion.repository.SesionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class SesionService {

    public static final Duration DURACION = Duration.ofHours(12);
    /** Sin renovarse este tiempo se cierra. La pantalla renueva sola mientras está abierta. */
    public static final Duration INACTIVIDAD = Duration.ofMinutes(30);

    private static final SecureRandom AZAR = new SecureRandom();

    private final SesionRepository sesiones;
    private final JwtService jwtService;

    /** cookie: el secreto que renueva la sesión; solo viaja en la cookie httpOnly. */
    public record Ingreso(String cookie, LoginResponseDTO datos) {}

    public Ingreso abrir(Usuario usuario) {
        LocalDateTime ahora = LocalDateTime.now();
        sesiones.borrarVencidas(ahora, ahora.minus(INACTIVIDAD));

        byte[] bytes = new byte[32];
        AZAR.nextBytes(bytes);
        String cookie = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Sesion sesion = new Sesion();
        sesion.setTokenHash(hash(cookie));
        sesion.setUsuario(usuario);
        sesion.setRenovada(ahora);
        sesion.setVence(ahora.plus(DURACION));
        return new Ingreso(cookie, datos(sesiones.save(sesion)));
    }

    /** Vacío si ya no hay sesión: venció, la cerraron o el usuario está desactivado. */
    public Optional<LoginResponseDTO> renovar(String cookie) {
        LocalDateTime ahora = LocalDateTime.now();
        return sesiones.findByTokenHash(hash(cookie))
                .filter(s -> s.getVence().isAfter(ahora)
                        && s.getRenovada().isAfter(ahora.minus(INACTIVIDAD))
                        && s.getUsuario().isActivo())
                .filter(s -> sesiones.renovar(s.getId(), ahora) == 1)
                .map(this::datos);
    }

    @Transactional(readOnly = true)
    public boolean vigente(Long id, String nombreUsuario) {
        return sesiones.existsByIdAndUsuarioNombreUsuarioAndVenceAfter(id, nombreUsuario, LocalDateTime.now());
    }

    public void cerrar(String cookie) {
        sesiones.borrar(hash(cookie));
    }

    public void cerrarTodas(Usuario usuario) {
        sesiones.borrarTodas(usuario.getId());
    }

    public void cerrarOtras(Usuario usuario, Long actual) {
        sesiones.borrarOtras(usuario.getId(), actual);
    }

    private LoginResponseDTO datos(Sesion sesion) {
        Usuario usuario = sesion.getUsuario();
        LoginResponseDTO datos = new LoginResponseDTO();
        datos.setToken(jwtService.generar(usuario.getNombreUsuario(), sesion.getId()));
        datos.setNombreUsuario(usuario.getNombreUsuario());
        datos.setRol(usuario.getRol().name());
        return datos;
    }

    private static String hash(String cookie) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cookie.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
