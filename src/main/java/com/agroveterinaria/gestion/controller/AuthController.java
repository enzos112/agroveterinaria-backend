package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.LoginRequestDTO;
import com.agroveterinaria.gestion.dto.response.LoginResponseDTO;
import com.agroveterinaria.gestion.security.IngresoService;
import com.agroveterinaria.gestion.security.LimiteIngreso;
import com.agroveterinaria.gestion.security.SesionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String COOKIE = "agro_sesion";

    private final IngresoService ingresoService;
    private final SesionService sesionService;
    private final LimiteIngreso limiteIngreso;

    /** true en cuanto se publique con HTTPS. */
    @Value("${app.cookie-segura:false}")
    private boolean cookieSegura;

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO datos, HttpServletRequest request,
                                                  @CookieValue(name = COOKIE, required = false) String anterior) {
        limiteIngreso.contar(request.getRemoteAddr());
        SesionService.Ingreso ingreso = ingresoService.entrar(datos.getNombreUsuario(), datos.getContrasena());
        if (anterior != null) sesionService.cerrar(anterior);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(ingreso.cookie(), SesionService.DURACION))
                .body(ingreso.datos());
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponseDTO> renovar(@CookieValue(name = COOKIE, required = false) String cookie) {
        if (cookie == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return sesionService.renovar(cookie).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    /** Usa la cookie y no el token, que puede estar vencido justo al salir. */
    @PostMapping("/logout")
    public ResponseEntity<Void> salir(@CookieValue(name = COOKIE, required = false) String cookie) {
        if (cookie != null) sesionService.cerrar(cookie);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    private String cookie(String valor, Duration duracion) {
        return ResponseCookie.from(COOKIE, valor).httpOnly(true).secure(cookieSegura).sameSite("Strict")
                .path("/api/auth").maxAge(duracion).build().toString();
    }
}
