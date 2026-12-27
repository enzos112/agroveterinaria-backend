package com.agroveterinaria.gestion.security;

import com.agroveterinaria.gestion.model.Usuario;
import com.agroveterinaria.gestion.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class IngresoService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final SesionService sesionService;

    /** noRollbackFor: el intento fallido se tiene que guardar aunque se rechace el ingreso. */
    @Transactional(noRollbackFor = AuthenticationException.class)
    public SesionService.Ingreso entrar(String nombreUsuario, String contrasena) {
        // Con la fila bloqueada, varios intentos a la vez no se saltan la cuenta
        Usuario usuario = usuarioRepository.buscarParaIngreso(nombreUsuario).orElse(null);
        if (usuario != null) exigirDesbloqueado(usuario);

        try {
            // También cuando no existe: Spring tarda lo mismo y no delata qué usuarios hay
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(nombreUsuario, contrasena));
        } catch (BadCredentialsException e) {
            if (usuario != null) {
                usuario.anotarFallo();
                log.warn("Ingreso fallido, usuario id={}, intentos={}", usuario.getId(), usuario.getIntentosFallidos());
                exigirDesbloqueado(usuario);
            }
            throw e;
        }
        usuario.olvidarFallos();
        return sesionService.abrir(usuario);
    }

    private static void exigirDesbloqueado(Usuario usuario) {
        long segundos = usuario.segundosBloqueado();
        if (segundos > 0) throw new BloqueoException(segundos);
    }
}
