package com.agroveterinaria.gestion.reporte;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Un reporte de tarjetas y tablas: la pantalla, el PDF y el Excel lo dibujan sin saber de qué trata. */
public record ReporteTablas(String tipo, String titulo, LocalDate desde, LocalDate hasta,
                            List<Tarjeta> tarjetas, List<Seccion> secciones, String notas) {

    /** ESTADO es un texto que se muestra con color; PORCENTAJE va de 0 a 1. */
    public enum Formato { TEXTO, SOLES, CANTIDAD, ENTERO, PORCENTAJE, FECHA, FECHA_HORA, ESTADO }

    public record Tarjeta(String titulo, Object valor, Formato formato, String detalle) {}

    public record Columna(String titulo, Formato formato) {}

    /** total: un número solo en las columnas que se suman. Las filas «Anulada» se muestran, pero no se suman. */
    public record Seccion(String titulo, String descripcion, List<Columna> columnas, List<List<Object>> filas,
                          List<Object> total, String vacio) {

        public static Seccion de(String titulo, String descripcion, String vacio, List<Columna> columnas,
                                 List<List<Object>> filas, String... sumadas) {
            int estado = columnas.stream().map(Columna::formato).toList().indexOf(Formato.ESTADO);
            List<Object> total = null;
            if (!filas.isEmpty() && sumadas.length > 0) {
                List<List<Object>> vigentes = filas.stream().filter(f -> estado < 0 || !ANULADA.equals(f.get(estado))).toList();
                total = new ArrayList<>();
                for (int i = 0; i < columnas.size(); i++) {
                    int columna = i;
                    total.add(i == 0 ? "Total" : !List.of(sumadas).contains(columnas.get(i).titulo()) ? null
                            : vigentes.stream().filter(f -> f.get(columna) != null)
                            .map(f -> new BigDecimal(f.get(columna).toString())).reduce(BigDecimal.ZERO, BigDecimal::add));
                }
            }
            return new Seccion(titulo, descripcion, columnas, filas, total, vacio);
        }
    }

    public static final String ANULADA = "Anulada";
}
