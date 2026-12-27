package com.agroveterinaria.gestion.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LectorBoletaTests {

    @Test
    void leeLosProductosEnCualquierOrdenDeColumnasYNoLosTotales() {
        verificar("1 10.00 NIU ENG. CERDO X 40KG 90.00 900.00", "ENG. CERDO X 40KG", "10.00", "90.00");
        verificar("10 NIU 000123 ENG. CERDO X 40KG 76.27 90.00 762.70 900.00", "ENG. CERDO X 40KG", "10.00", "90.00");
        verificar("OXITETRACICLINA 100 ML 3 18.50 55.50", "OXITETRACICLINA 100 ML", "3.00", "18.50");
        verificar("SHAMPOO 250 ML UND S/ 12.50 4 S/ 50.00", "SHAMPOO 250 ML", "4.00", "12.50");
        verificar("1 1.00 NIU JERINGA 5 ML 2.00 2.00", "JERINGA 5 ML", "1.00", "2.00");
        verificar("1 5 SACO MAIZ AMARILLO 1,250.00 6,250.00", "SACO MAIZ AMARILLO", "5.00", "1250.00");
        verificar("3 2.00 NIU MUESTRA VITAMINA 0.00 0.00", "MUESTRA VITAMINA", "2.00", "0.00");
        for (String otra : List.of("SUB TOTAL 1.00 900.00 900.00", "OP. GRAVADA S/ 762.71", "I.G.V. 18% 137.29", "IMPORTE TOTAL S/ 900.00", "RUC 20123456789",
                "FECHA DE EMISION 27/12/2026", "AV. LOS OLIVOS 123 LIMA", "", "10 20 200.00", "SON: NOVECIENTOS CON 00/100 SOLES")) {
            assertEquals(List.of(), LectorBoleta.renglones(otra), otra);
        }
    }

    void verificar(String linea, String texto, String cantidad, String precio) {
        var r = LectorBoleta.renglones(linea);
        assertEquals(1, r.size(), linea);
        assertEquals(List.of(texto, cantidad, precio), List.of(r.getFirst().texto(), r.getFirst().cantidad().toString(), r.getFirst().precio().toString()), linea);
    }

    @Test
    void elParecidoEntiendeAbreviadosYNoConfundeMedidas() {
        assertTrue(parecido("ENG. CERDO X 40KG", "ENGORDE CERDOS") > 0.6);
        assertTrue(parecido("Conc. Ponedora 40 kg", "CONCENTRADO PONEDORAS") > 0.6);
        assertTrue(parecido("OXITETRACILINA 100ML", "OXITETRACICLINA 100 ML") > 0.6);
        assertTrue(parecido("SHAMPOO ANTIPULGAS 250ML", "SHAMPOO ANTIPULGAS 250 ML") > parecido("SHAMPOO ANTIPULGAS 250ML", "SHAMPOO"));
        assertTrue(parecido("SHAMPOO ANTIPULGAS 500ML", "SHAMPOO ANTIPULGAS 250 ML") < 0.6);
        assertTrue(parecido("UREA AGRICOLA 50KG", "ENGORDE CERDOS") < 0.3);
        assertTrue(parecido("ENGORDE POLLOS", "ENGORDE CERDOS") < 0.5);
    }

    double parecido(String boleta, String producto) {
        return LectorBoleta.parecido(boleta, producto, "SACO");
    }
}
