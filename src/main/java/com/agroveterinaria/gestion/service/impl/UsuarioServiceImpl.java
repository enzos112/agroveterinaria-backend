package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.ActualizarUsuarioDTO;
import com.agroveterinaria.gestion.dto.request.CambiarContrasenaDTO;
import com.agroveterinaria.gestion.dto.request.CrearUsuarioDTO;
import com.agroveterinaria.gestion.model.Usuario;
import com.agroveterinaria.gestion.repository.UsuarioRepository;
import com.agroveterinaria.gestion.security.SesionService;
import com.agroveterinaria.gestion.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final SesionService sesionService;

    @Override
    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarioRepository.findAll(Sort.by("id"));
    }

    @Override
    public Usuario crear(CrearUsuarioDTO dto) {
        if (usuarioRepository.findByNombreUsuario(dto.getNombreUsuario()).isPresent()) {
            throw new IllegalArgumentException("Ya existe el usuario " + dto.getNombreUsuario() + ".");
        }
        Usuario usuario = new Usuario();
        usuario.setNombreUsuario(dto.getNombreUsuario());
        usuario.setContrasena(passwordEncoder.encode(dto.getContrasena()));
        usuario.setNombreCompleto(dto.getNombreCompleto().trim());
        usuario.setRol(dto.getRol());
        return usuarioRepository.save(usuario);
    }

    /** No se borran: sus ventas y movimientos llevan su nombre. Se desactivan. */
    @Override
    public Usuario actualizar(Long id, ActualizarUsuarioDTO dto) {
        Usuario usuario = buscar(id);
        // Así siempre queda al menos un administrador que pueda entrar
        if (esElActual(usuario) && (!dto.getActivo() || dto.getRol() != usuario.getRol())) {
            throw new IllegalArgumentException("No puedes desactivarte ni cambiar tu propio rol. Pídeselo a otro administrador.");
        }
        if (!dto.getActivo() || dto.getRol() != usuario.getRol()) sesionService.cerrarTodas(usuario);
        usuario.setNombreCompleto(dto.getNombreCompleto().trim());
        usuario.setRol(dto.getRol());
        usuario.setActivo(dto.getActivo());
        return usuario;
    }

    @Override
    public void cambiarContrasena(Long id, CambiarContrasenaDTO dto) {
        Usuario usuario = buscar(id);
        if (esElActual(usuario)) {
            throw new IllegalArgumentException("Para cambiar la tuya usa «Cambiar mi contraseña».");
        }
        usuario.setContrasena(passwordEncoder.encode(dto.getNueva()));
        usuario.olvidarFallos();
        sesionService.cerrarTodas(usuario);
    }

    @Override
    public void cambiarMiContrasena(CambiarContrasenaDTO dto) {
        Usuario usuario = usuarioRepository.findByNombreUsuario(nombreActual())
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
        if (dto.getActual() == null || !passwordEncoder.matches(dto.getActual(), usuario.getContrasena())) {
            throw new IllegalArgumentException("La contraseña actual no es correcta.");
        }
        usuario.setContrasena(passwordEncoder.encode(dto.getNueva()));
        // Si alguien más la sabía, queda fuera; este equipo sigue dentro
        sesionService.cerrarOtras(usuario, (Long) SecurityContextHolder.getContext().getAuthentication().getDetails());
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id).orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
    }

    private static boolean esElActual(Usuario usuario) {
        return usuario.getNombreUsuario().equals(nombreActual());
    }

    private static String nombreActual() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
