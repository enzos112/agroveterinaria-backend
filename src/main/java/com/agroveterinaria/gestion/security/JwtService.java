package com.agroveterinaria.gestion.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Duration;
import java.util.Date;

@Service
public class JwtService {

    /** Corto: el navegador lo renueva con la cookie mientras la sesión siga abierta. */
    private static final Duration DURACION = Duration.ofMinutes(15);
    private static final String SESION = "sid";

    private final Key clave;

    public JwtService(@Value("${jwt.secret}") String secreto) {
        this.clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
    }

    public String generar(String nombreUsuario, Long sesionId) {
        long ahora = System.currentTimeMillis();
        return Jwts.builder()
                .setSubject(nombreUsuario)
                .claim(SESION, sesionId)
                .setIssuedAt(new Date(ahora))
                .setExpiration(new Date(ahora + DURACION.toMillis()))
                .signWith(clave, SignatureAlgorithm.HS256)
                .compact();
    }

    /** Lanza JwtException si venció o lo firmó otra clave. */
    public Claims leer(String token) {
        return Jwts.parserBuilder().setSigningKey(clave).build().parseClaimsJws(token).getBody();
    }

    public static Long sesionDe(Claims datos) {
        return datos.get(SESION, Long.class);
    }
}
