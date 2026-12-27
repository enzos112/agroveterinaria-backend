package com.agroveterinaria.gestion.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final SesionService sesionService;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            try {
                autenticar(jwtService.leer(authHeader.substring(7)));
            } catch (JwtException | IllegalArgumentException e) {
                // Vencido o firmado con otra clave: sigue sin sesión, para que pueda volver a entrar
            }
        }
        filterChain.doFilter(request, response);
    }

    private void autenticar(Claims datos) {
        Long sesionId = JwtService.sesionDe(datos);
        // El token por sí solo no basta: al cerrar la sesión deja de servir en el acto
        if (sesionId == null || !sesionService.vigente(sesionId, datos.getSubject())) return;

        UserDetails usuario = userDetailsService.loadUserByUsername(datos.getSubject());
        if (!usuario.isEnabled()) return;
        var autenticacion = new UsernamePasswordAuthenticationToken(usuario, null, usuario.getAuthorities());
        autenticacion.setDetails(sesionId); // UsuarioServiceImpl lo usa para no cerrar la sesión propia
        SecurityContextHolder.getContext().setAuthentication(autenticacion);
    }
}
