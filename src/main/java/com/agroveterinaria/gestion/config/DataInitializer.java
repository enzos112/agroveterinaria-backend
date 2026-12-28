package com.agroveterinaria.gestion.config;

import com.agroveterinaria.gestion.model.UnidadMedida;
import com.agroveterinaria.gestion.model.Usuario;
import com.agroveterinaria.gestion.repository.UnidadMedidaRepository;
import com.agroveterinaria.gestion.repository.UsuarioRepository;
import com.agroveterinaria.gestion.service.HistorialPrecios;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final UnidadMedidaRepository unidadRepository;
    private final HistorialPrecios historialPrecios;

    @Value("${app.admin-usuario:admin}")
    private String adminUsuario;

    /** Va en secretos.properties o en la variable APP_ADMIN_CONTRASENA, nunca en el código: el repositorio es público. */
    @Value("${app.admin-contrasena:}")
    private String adminContrasena;

    /** Las únicas unidades del sistema. Los envases (saco, caja, bolsa) se escriben en cada producto. */
    private static final Map<String, String> UNIDADES = Map.of("KILOGRAMOS", "KG", "UNIDAD", "UND", "MILILITROS", "ML", "METROS", "M", "LITROS", "L", "SACO", "SACO");

    @Override
    public void run(String... args) throws Exception {
        UNIDADES.forEach((nombre, abreviatura) -> {
            if (unidadRepository.existsByNombre(nombre)) return;
            UnidadMedida unidad = new UnidadMedida();
            unidad.setNombre(nombre);
            unidad.setAbreviatura(abreviatura);
            unidadRepository.save(unidad);
        });
        historialPrecios.anotarIniciales();
        // Solo con la base vacía: si después cambian el nombre del administrador, no se crea otro
        if (usuarioRepository.count() == 0) {
            if (adminContrasena == null || adminContrasena.isBlank()) {
                throw new IllegalStateException("Falta app.admin-contrasena (APP_ADMIN_CONTRASENA) para crear el primer administrador.");
            }

            Usuario admin = new Usuario();
            admin.setNombreUsuario(adminUsuario);

            admin.setContrasena(passwordEncoder.encode(adminContrasena));

            admin.setNombreCompleto("Administrador Principal");
            admin.setRol(Usuario.Rol.ADMIN);
            admin.setActivo(true);

            usuarioRepository.save(admin);
        }
    }
}