package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.reporte.ReporteTablas.*;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IgnoredErrorType;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFSheet;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;

import static com.agroveterinaria.gestion.reporte.Estilo.*;

/** Una hoja de resumen y otra por cada tabla. */
public class TablasExcel extends ExcelBase {

    private static final Color[] FONDOS = {TINTA, VERDE_SUAVE, GRIS_SUAVE, VERDE_SUAVE, GRIS_SUAVE};
    private static final int ANCHO_MINIMO = 100;

    private final ReporteTablas r;

    public TablasExcel(ReporteTablas reporte) {
        super(reporte.titulo(), periodo(reporte.desde(), reporte.hasta()));
        this.r = reporte;
    }

    @Override
    protected void contenido() {
        int n = r.tarjetas().size();
        int[] anchos = new int[n];
        Arrays.fill(anchos, 32);
        XSSFSheet hoja = hoja("Resumen", VERDE, anchos);
        hoja.getPrintSetup().setLandscape(true);
        for (int i = 0; i < n; i++) {
            Tarjeta t = r.tarjetas().get(i);
            tarjeta(hoja, 4, i, t.titulo(), t.valor(), t.formato() == Formato.SOLES ? SOLES_SIN_ROJO : formato(t.formato()), t.detalle(), FONDOS[i]);
        }
        if (r.notas() != null) nota(hoja, 8, n, r.notas());
        for (int i = 0; i < r.secciones().size(); i++) seccion(r.secciones().get(i), VERDE_MEDIO);
    }

    private void seccion(Seccion s, Color pestana) {
        int columnas = s.columnas().size(), filas = s.filas().size(), titulos = 4;
        XSSFSheet hoja = hoja(s.titulo(), pestana, anchos(s));
        hoja.getPrintSetup().setLandscape(true);
        var descripcion = estilo(Color.WHITE, GRIS, false, 10, HorizontalAlignment.LEFT, TEXTO_LIBRE, LINEA);
        for (int i = 0; i < columnas; i++) poner(hoja, 3, i, i == 0 ? s.descripcion() : null, descripcion);
        hoja.addMergedRegion(new CellRangeAddress(3, 3, 0, columnas - 1));
        hoja.getRow(3).setHeightInPoints(32);

        tabla(hoja, titulos, s.columnas().stream().map(Columna::titulo).toArray(String[]::new),
                s.columnas().stream().map(c -> formato(c.formato())).toArray(String[]::new),
                s.filas().stream().map(List::toArray).toList(), s.vacio(), totales(s));
        hoja.createFreezePane(0, titulos + 1);
        if (filas == 0) return;
        hoja.setAutoFilter(new CellRangeAddress(titulos, titulos + filas, 0, columnas - 1));
        // El RUC, el celular y los códigos son texto a propósito
        hoja.addIgnoredErrors(new CellRangeAddress(titulos + 1, titulos + filas, 0, columnas - 1), IgnoredErrorType.NUMBER_STORED_AS_TEXT);
    }

    /** Vacío si la tabla no lleva total. */
    private static String[] totales(Seccion s) {
        if (s.total() == null) return new String[0];
        String[] total = new String[s.columnas().size()];
        total[0] = "Total";
        int estado = s.columnas().stream().map(Columna::formato).toList().indexOf(Formato.ESTADO);
        boolean anuladas = estado >= 0 && s.filas().stream().anyMatch(f -> ReporteTablas.ANULADA.equals(f.get(estado)));
        for (int i = 1; i < total.length; i++) {
            if (s.total().get(i) == null) continue;
            String rango = rango(i);
            total[i] = anuladas ? "=SUMIF(" + rango(estado) + ",\"<>" + ReporteTablas.ANULADA + "\"," + rango + ")" : "=SUM(" + rango + ")";
        }
        return total;
    }

    private static String rango(int columna) {
        String letra = CellReference.convertNumToColString(columna);
        return letra + "{a}:" + letra + "{z}";
    }

    /** Según lo más largo de cada columna; el margen deja sitio a la flecha del filtro. */
    private static int[] anchos(Seccion s) {
        int[] anchos = new int[s.columnas().size()];
        for (int i = 0; i < anchos.length; i++) {
            int columna = i;
            Columna c = s.columnas().get(i);
            int dato = s.filas().stream().mapToInt(f -> mostrar(f.get(columna), c.formato()).length()).max().orElse(0);
            int total = s.total() == null || i == 0 ? 0 : mostrar(s.total().get(i), c.formato()).length();
            anchos[i] = Math.max(c.titulo().length() + 5, Math.min(48, Math.max(dato, total) + 3));
        }
        // Que quepan el nombre del negocio y las fechas del encabezado
        int falta = ANCHO_MINIMO - Arrays.stream(anchos).sum();
        if (falta > 0) for (int i = 0; i < anchos.length; i++) anchos[i] += Math.ceilDiv(falta, anchos.length);
        return anchos;
    }

    private static String formato(Formato formato) {
        return switch (formato) {
            case TEXTO -> TEXTO_LIBRE;
            case SOLES -> SOLES;
            case CANTIDAD -> CANTIDAD;
            case ENTERO -> ENTERO;
            case PORCENTAJE -> PORCENTAJE;
            case FECHA -> "dd/mm/yyyy";
            case FECHA_HORA -> "dd/mm/yyyy hh:mm";
            case ESTADO -> ESTADO;
        };
    }
}
