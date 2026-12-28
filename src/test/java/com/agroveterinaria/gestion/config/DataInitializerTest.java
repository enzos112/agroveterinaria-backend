package com.agroveterinaria.gestion.config;

import com.agroveterinaria.gestion.repository.UnidadMedidaRepository;
import com.agroveterinaria.gestion.repository.UsuarioRepository;
import com.agroveterinaria.gestion.service.HistorialPrecios;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DataInitializerTest {

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final DataInitializer inicio = new DataInitializer(
            usuarios, mock(PasswordEncoder.class), mock(UnidadMedidaRepository.class), mock(HistorialPrecios.class));

    @Test
    void sinContrasenaConfiguradaNoCreaUnAdministradorConocido() {
        assertThrows(IllegalStateException.class, inicio::run);
        verify(usuarios, never()).save(any());
    }

    @Test
    void siYaHayUsuariosNoCreaOtroAdministrador() throws Exception {
        when(usuarios.count()).thenReturn(1L);
        inicio.run();
        verify(usuarios, never()).save(any());
    }
}
