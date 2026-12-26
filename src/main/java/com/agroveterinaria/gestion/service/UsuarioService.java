package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.ActualizarUsuarioDTO;
import com.agroveterinaria.gestion.dto.request.CambiarContrasenaDTO;
import com.agroveterinaria.gestion.dto.request.CrearUsuarioDTO;
import com.agroveterinaria.gestion.model.Usuario;

import java.util.List;

public interface UsuarioService {
    List<Usuario> listar();
    Usuario crear(CrearUsuarioDTO dto);
    Usuario actualizar(Long id, ActualizarUsuarioDTO dto);
    void cambiarContrasena(Long id, CambiarContrasenaDTO dto);
    void cambiarMiContrasena(CambiarContrasenaDTO dto);
}
