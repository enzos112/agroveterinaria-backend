package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.ActualizarUsuarioDTO;
import com.agroveterinaria.gestion.dto.request.CambiarContrasenaDTO;
import com.agroveterinaria.gestion.dto.request.CrearUsuarioDTO;
import com.agroveterinaria.gestion.model.Usuario;
import com.agroveterinaria.gestion.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Solo para ADMIN, menos cambiar la contraseña propia. Ver SecurityConfig. */
@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;

    @GetMapping
    public ResponseEntity<List<Usuario>> listar() {
        return ResponseEntity.ok(usuarioService.listar());
    }

    @PostMapping
    public ResponseEntity<Usuario> crear(@Valid @RequestBody CrearUsuarioDTO dto) {
        return ResponseEntity.ok(usuarioService.crear(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Usuario> actualizar(@PathVariable Long id, @Valid @RequestBody ActualizarUsuarioDTO dto) {
        return ResponseEntity.ok(usuarioService.actualizar(id, dto));
    }

    @PutMapping("/{id}/contrasena")
    public ResponseEntity<Void> cambiarContrasena(@PathVariable Long id, @Valid @RequestBody CambiarContrasenaDTO dto) {
        usuarioService.cambiarContrasena(id, dto);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/mi-contrasena")
    public ResponseEntity<Void> cambiarMiContrasena(@Valid @RequestBody CambiarContrasenaDTO dto) {
        usuarioService.cambiarMiContrasena(dto);
        return ResponseEntity.noContent().build();
    }
}
