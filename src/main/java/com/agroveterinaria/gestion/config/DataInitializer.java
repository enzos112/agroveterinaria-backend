package com.agroveterinaria.gestion.config;

import com.agroveterinaria.gestion.model.UnidadMedida;
import com.agroveterinaria.gestion.model.Usuario;
import com.agroveterinaria.gestion.repository.UnidadMedidaRepository;
import com.agroveterinaria.gestion.repository.UsuarioRepository;
import com.agroveterinaria.gestion.service.HistorialPrecios;
import lombok.RequiredArgsConstructor;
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
        if (usuarioRepository.findByNombreUsuario("admin").isEmpty()) {

            Usuario admin = new Usuario();
            admin.setNombreUsuario("admin");

            admin.setContrasena(passwordEncoder.encode("clave-de-prueba"));

            admin.setNombreCompleto("Administrador Principal");
            admin.setRol(Usuario.Rol.ADMIN);
            admin.setActivo(true);

            usuarioRepository.save(admin);

            System.out.println("---------------------------------------------");
            System.out.println(" USUARIO ADMIN CREADO (VERSIÓN ESPAÑOL)");
            System.out.println(" User: admin");
            System.out.println(" Pass: clave-de-prueba");
            System.out.println("---------------------------------------------");
        }
    }
}