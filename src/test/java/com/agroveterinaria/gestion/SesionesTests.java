package com.agroveterinaria.gestion;

import com.agroveterinaria.gestion.model.Sesion;
import com.agroveterinaria.gestion.model.Usuario;
import com.agroveterinaria.gestion.repository.SesionRepository;
import com.agroveterinaria.gestion.repository.UsuarioRepository;
import com.agroveterinaria.gestion.security.BloqueoException;
import com.agroveterinaria.gestion.security.LimiteIngreso;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SesionesTests {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired SesionRepository sesiones;
    @Autowired PasswordEncoder encoder;

    record Entrada(String token, Cookie cookie) {}

    String nombre;

    @BeforeEach
    void preparar() {
        nombre = "u" + UUID.randomUUID().toString().substring(0, 8);
        Usuario u = new Usuario();
        u.setNombreUsuario(nombre);
        u.setContrasena(encoder.encode("clave-123"));
        u.setNombreCompleto("Ana");
        u.setRol(Usuario.Rol.VENDEDOR);
        usuarios.save(u);
    }

    @Test
    void laCookieNoLaLeeElNavegadorYRenuevaLaSesion() throws Exception {
        ingresar(nombre, "clave-123").andExpect(status().isOk())
                .andExpect(cookie().httpOnly("agro_sesion", true))
                .andExpect(cookie().path("agro_sesion", "/api/auth"))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")));
        Entrada e = entrar(nombre, "clave-123");
        renovar(e).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreUsuario").value(nombre)).andExpect(jsonPath("$.rol").value("VENDEDOR"));
        assertFalse(sesiones.findAll().stream().anyMatch(s -> s.getTokenHash().equals(e.cookie().getValue())));
        mvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").cookie(new Cookie("agro_sesion", "inventada"))).andExpect(status().isUnauthorized());
    }

    @Test
    void salirInvalidaElTokenYLaCookie() throws Exception {
        Entrada e = entrar(nombre, "clave-123");
        productos(e).andExpect(status().isOk());
        mvc.perform(post("/api/auth/logout").cookie(e.cookie())).andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("agro_sesion", 0));
        productos(e).andExpect(status().isUnauthorized());
        renovar(e).andExpect(status().isUnauthorized());
    }

    @Test
    void seCierraPorInactividadYAlCumplirElMaximo() throws Exception {
        Entrada inactiva = entrar(nombre, "clave-123");
        Sesion s = ultima();
        s.setRenovada(LocalDateTime.now().minusMinutes(31));
        sesiones.save(s);
        renovar(inactiva).andExpect(status().isUnauthorized());

        Entrada larga = entrar(nombre, "clave-123");
        s = ultima();
        s.setVence(LocalDateTime.now().minusSeconds(1));
        sesiones.save(s);
        renovar(larga).andExpect(status().isUnauthorized());
        productos(larga).andExpect(status().isUnauthorized());
    }

    @Test
    void cambiarLaClaveCierraLosOtrosEquipos() throws Exception {
        Entrada caja = entrar(nombre, "clave-123"), celular = entrar(nombre, "clave-123");
        mvc.perform(put("/api/usuarios/mi-contrasena").header("Authorization", "Bearer " + caja.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"actual\":\"clave-123\",\"nueva\":\"nueva-123\"}"))
                .andExpect(status().isNoContent());
        productos(caja).andExpect(status().isOk());
        renovar(caja).andExpect(status().isOk());
        productos(celular).andExpect(status().isUnauthorized());
        renovar(celular).andExpect(status().isUnauthorized());
    }

    @Test
    void siElAdministradorCambiaLaClaveOElRolSeCierraTodo() throws Exception {
        String admin = entrar("admin", "clave-de-prueba").token(), ruta = "/api/usuarios/" + usuario().getId();
        Entrada e = entrar(nombre, "clave-123");
        mvc.perform(put(ruta + "/contrasena").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nueva\":\"puesta-123\"}")).andExpect(status().isNoContent());
        productos(e).andExpect(status().isUnauthorized());

        e = entrar(nombre, "puesta-123");
        mvc.perform(put(ruta).header("Authorization", "Bearer " + admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombreCompleto\":\"Ana\",\"rol\":\"ADMIN\",\"activo\":true}")).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("intentosFallidos"))))
                .andExpect(content().string(not(containsString("bloqueado"))));
        renovar(e).andExpect(status().isUnauthorized());
    }

    @Test
    void elQuintoErrorBloqueaAunqueLuegoAcierte() throws Exception {
        for (int i = 0; i < 4; i++) ingresar(nombre, "mala").andExpect(status().isUnauthorized());
        ingresar(nombre, "mala").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.segundos").value(allOf(greaterThan(50), lessThanOrEqualTo(60))));
        ingresar(nombre, "clave-123").andExpect(status().isTooManyRequests());

        Usuario u = usuario();
        u.setBloqueadoHasta(LocalDateTime.now().minusSeconds(1));
        usuarios.save(u);
        ingresar(nombre, "mala").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.segundos").value(greaterThan(280)));

        u = usuario();
        u.setBloqueadoHasta(LocalDateTime.now().minusSeconds(1));
        usuarios.save(u);
        entrar(nombre, "clave-123");
        assertEquals(0, usuario().getIntentosFallidos());
    }

    @Test
    void unMismoEquipoNoPuedeProbarSinLimite() {
        LimiteIngreso limite = new LimiteIngreso(2);
        limite.contar("a");
        limite.contar("a");
        assertThrows(BloqueoException.class, () -> limite.contar("a"));
        assertDoesNotThrow(() -> limite.contar("b"));
    }

    @Test
    void soloSeAceptaElSistemaYVanLasCabeceras() throws Exception {
        mvc.perform(options("/api/productos").header("Origin", "http://otro.com").header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
        mvc.perform(options("/api/productos").header("Origin", "http://localhost:5173").header("Access-Control-Request-Method", "GET"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(get("/api/productos")).andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Content-Security-Policy"));
    }

    Usuario usuario() { return usuarios.findByNombreUsuario(nombre).orElseThrow(); }

    Sesion ultima() {
        return sesiones.findAll().stream().filter(s -> s.getUsuario().getNombreUsuario().equals(nombre))
                .reduce((a, b) -> b).orElseThrow();
    }

    ResultActions ingresar(String usuario, String clave) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombreUsuario\":\"%s\",\"contrasena\":\"%s\"}".formatted(usuario, clave)));
    }

    Entrada entrar(String usuario, String clave) throws Exception {
        MockHttpServletResponse r = ingresar(usuario, clave).andExpect(status().isOk()).andReturn().getResponse();
        return new Entrada(JsonPath.read(r.getContentAsString(), "$.token"), r.getCookie("agro_sesion"));
    }

    ResultActions renovar(Entrada e) throws Exception { return mvc.perform(post("/api/auth/refresh").cookie(e.cookie())); }

    ResultActions productos(Entrada e) throws Exception {
        return mvc.perform(get("/api/productos").header("Authorization", "Bearer " + e.token()));
    }
}
