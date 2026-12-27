package com.agroveterinaria.gestion.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Frena a quien prueba muchos usuarios desde un mismo equipo; el bloqueo de cada cuenta está en Usuario.
 * shortcut: cuenta en memoria y por IP de conexión, cambiarlo si hay varios servidores o un proxy delante.
 */
@Component
public class LimiteIngreso {

    private static final long VENTANA_MS = 60_000;

    private final int maximo;
    private final Map<String, Integer> intentos = new HashMap<>();
    private long inicio;

    public LimiteIngreso(@Value("${app.ingresos-por-minuto:30}") int maximo) {
        this.maximo = maximo;
    }

    public synchronized void contar(String ip) {
        long ahora = System.currentTimeMillis();
        if (ahora - inicio >= VENTANA_MS) {
            inicio = ahora;
            intentos.clear();
        }
        if (intentos.merge(ip, 1, Integer::sum) > maximo) {
            throw new BloqueoException((inicio + VENTANA_MS - ahora) / 1000);
        }
    }
}
