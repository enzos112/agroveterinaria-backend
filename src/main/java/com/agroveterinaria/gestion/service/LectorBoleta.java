package com.agroveterinaria.gestion.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Lee los renglones de una boleta o factura en PDF y dice cuánto se parecen dos nombres.
 * shortcut: solo PDF con texto y renglones de una línea; un PDF escaneado sale vacío y necesitaría OCR.
 */
public final class LectorBoleta {

    public record Renglon(String texto, BigDecimal cantidad, BigDecimal precio) {}

    private record Numero(int indice, BigDecimal valor, boolean conPunto) {}

    private static final int MAX_PAGINAS = 15;
    private static final Pattern NUMERO = Pattern.compile("(\\d{1,3}(,\\d{3})+|\\d+)(\\.\\d+)?");
    /** Renglones de totales: también tienen cifras que se multiplican. */
    private static final Pattern NO_ES_PRODUCTO = Pattern.compile("^(SUB ?TOTAL|TOTAL|OP |OPERACION|VALOR (DE )?VENTA|IMPORTE|DESCUENTO|DSCTO|ANTICIPO|SON |CUOTA|FECHA|RUC|ISC|ICBPER)\\b.*"
            + "|.*\\b(I ?G ?V|GRAVADAS?|EXONERADAS?|INAFECTAS?|TOTAL A PAGAR|IMPORTE TOTAL)\\b.*");
    private static final Set<String> UNIDADES = Set.of("NIU", "ZZ", "KGM", "LTR", "MTR", "BG", "BX", "UND", "UNID", "UNIDAD", "UNIDADES", "UN");
    private static final Set<String> SIN_PESO = Set.of("DE", "X", "CON", "PARA", "POR", "EL", "LA", "LOS", "Y", "EN", "MARCA");

    private LectorBoleta() {}

    public static List<Renglon> leer(byte[] pdf) {
        try (var documento = Loader.loadPDF(pdf)) {
            if (documento.getNumberOfPages() > MAX_PAGINAS) throw new IllegalArgumentException("El PDF tiene demasiadas páginas. El máximo es " + MAX_PAGINAS + ".");
            var lector = new PDFTextStripper();
            // Cada renglón de la tabla en una línea, aunque el PDF la guarde por columnas
            lector.setSortByPosition(true);
            return renglones(lector.getText(documento));
        } catch (IOException e) {
            throw new IllegalArgumentException("No se pudo abrir ese PDF. Puede estar dañado o tener contraseña.");
        }
    }

    static List<Renglon> renglones(String texto) {
        return texto.lines().map(LectorBoleta::renglon).filter(Objects::nonNull).toList();
    }

    /** Un renglón es de un producto si tiene cantidad × precio = importe, estén en el orden que estén. */
    private static Renglon renglon(String linea) {
        if (NO_ES_PRODUCTO.matcher(normalizar(linea)).matches()) return null;
        List<String> partes = Stream.of(linea.replaceAll("(?i)S/\\.?", " ").trim().split("\\s+")).toList();
        int primera = 0;
        while (primera < partes.size() && (partes.get(primera).chars().filter(Character::isLetter).count() < 2 || UNIDADES.contains(normalizar(partes.get(primera))))) primera++;
        if (primera == partes.size()) return null;

        List<Numero> numeros = new ArrayList<>();
        for (int i = 0; i < partes.size(); i++) {
            // «10,50» es decimal; «1,050» son miles
            String parte = partes.get(i).matches("\\d+,\\d{1,2}") ? partes.get(i).replace(',', '.') : partes.get(i);
            if (NUMERO.matcher(parte).matches() && parte.length() <= 12) numeros.add(new Numero(i, new BigDecimal(parte.replace(",", "")), parte.contains(".")));
        }

        Numero cantidad = null, precio = null, importe = null;
        for (Numero t : numeros) {
            if (!t.conPunto || t.valor.signum() == 0 || importe != null && t.valor.compareTo(importe.valor) < 0) continue;
            for (int i = 0; i < numeros.size(); i++) {
                for (int j = i + 1; j < numeros.size(); j++) {
                    Numero a = numeros.get(i), b = numeros.get(j);
                    if (a == t || b == t || !multiplica(a.valor, b.valor, t.valor)) continue;
                    // Casi siempre va primero la cantidad; se nota al revés si el precio es el único con decimales
                    boolean alReves = a.conPunto && !b.conPunto;
                    Numero q = alReves ? b : a, p = alReves ? a : b;
                    // Con el mismo importe, 1 suele ser el número de renglón y no la cantidad
                    if (importe != null && t.valor.compareTo(importe.valor) == 0 && q.valor.min(p.valor).compareTo(cantidad.valor.min(precio.valor)) <= 0) continue;
                    cantidad = q;
                    precio = p;
                    importe = t;
                }
            }
        }
        if (importe == null) {
            // Bonificación: viene con precio e importe en 0
            if (numeros.stream().filter(n -> n.conPunto && n.valor.signum() == 0).count() < 2) return null;
            int desde = primera;
            cantidad = numeros.stream().filter(n -> n.indice < desde && n.valor.signum() > 0).reduce((x, y) -> y)
                    .or(() -> numeros.stream().filter(n -> n.indice > desde && n.valor.signum() > 0).reduce((x, y) -> y)).orElse(null);
            if (cantidad == null) return null;
            precio = importe = numeros.stream().filter(n -> n.valor.signum() == 0).findFirst().orElseThrow();
        }

        int inicio = primera, fin = partes.size();
        for (Numero n : List.of(cantidad, precio, importe)) if (n.indice > inicio) fin = Math.min(fin, n.indice);
        // Un descuento u otra cifra entre el nombre y el precio
        while (fin - 1 > inicio && partes.get(fin - 1).matches("[\\d,]*\\.\\d+|-")) fin--;
        while (fin - 1 > inicio && UNIDADES.contains(normalizar(partes.get(fin - 1)))) fin--;
        String nombre = String.join(" ", partes.subList(inicio, fin));
        if (cantidad.valor.precision() - cantidad.valor.scale() > 8 || precio.valor.precision() - precio.valor.scale() > 8) return null;
        return new Renglon(nombre.length() > 190 ? nombre.substring(0, 190) : nombre, cantidad.valor.setScale(2, RoundingMode.HALF_UP), precio.valor.setScale(2, RoundingMode.HALF_UP));
    }

    /** El precio puede venir redondeado a 2 decimales: la tolerancia crece con la cantidad. */
    private static boolean multiplica(BigDecimal a, BigDecimal b, BigDecimal total) {
        if (a.signum() == 0 || b.signum() == 0) return false;
        BigDecimal margen = a.min(b).multiply(new BigDecimal("0.006")).max(new BigDecimal("0.02"));
        return a.multiply(b).subtract(total).abs().compareTo(margen) <= 0;
    }

    // ---------- parecido ----------

    /** Sin tildes ni signos, en mayúsculas y con los números aparte: «Conc. x 40kg» → «CONC X 40 KG». */
    public static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT)
                .replaceAll("(?<=\\d)(?=[A-Z])|(?<=[A-Z])(?=\\d)", " ").replaceAll("[^A-Z0-9]+", " ").trim();
    }

    /** De 0 a 1. Pesa sobre todo que el nombre del producto esté en la boleta, aunque venga abreviado. */
    public static double parecido(String boleta, String producto, String presentacion) {
        List<String> suyas = palabras(boleta), nuestras = palabras(producto);
        double valor = 0.75 * cubre(suyas, nuestras) + 0.1 * cubre(suyas, palabras(presentacion)) + 0.15 * cubre(nuestras, suyas);
        // 250 ML no es 500 ML aunque el resto sea igual
        List<String> cifras = nuestras.stream().filter(LectorBoleta::esCifra).toList();
        boolean otraMedida = !cifras.isEmpty() && suyas.stream().anyMatch(LectorBoleta::esCifra) && Collections.disjoint(cifras, suyas);
        return otraMedida ? valor * 0.6 : valor;
    }

    private static List<String> palabras(String texto) {
        return Stream.of(normalizar(texto).split(" ")).filter(p -> !p.isEmpty() && !SIN_PESO.contains(p)).toList();
    }

    private static boolean esCifra(String palabra) {
        return Character.isDigit(palabra.charAt(0));
    }

    private static double cubre(List<String> donde, List<String> cuales) {
        double total = cuales.stream().mapToInt(String::length).sum();
        return total == 0 ? 0 : cuales.stream().mapToDouble(p -> p.length() * donde.stream().mapToDouble(q -> igualdad(p, q)).max().orElse(0)).sum() / total;
    }

    private static double igualdad(String a, String b) {
        if (a.equals(b)) return 1;
        if (esCifra(a) || esCifra(b)) return 0;
        // «ENG» por ENGORDE, «CERDO» por CERDOS
        if (Math.min(a.length(), b.length()) >= 3 && (a.startsWith(b) || b.startsWith(a))) return 0.85;
        double letras = 2.0 * comunes(a, b) / (a.length() + b.length() - 2);
        return letras > 0.6 ? letras : 0;
    }

    /** Pares de letras seguidas que comparten: aguanta una letra cambiada. */
    private static int comunes(String a, String b) {
        List<String> pares = new ArrayList<>();
        for (int i = 0; i < b.length() - 1; i++) pares.add(b.substring(i, i + 2));
        int n = 0;
        for (int i = 0; i < a.length() - 1; i++) if (pares.remove(a.substring(i, i + 2))) n++;
        return n;
    }
}
