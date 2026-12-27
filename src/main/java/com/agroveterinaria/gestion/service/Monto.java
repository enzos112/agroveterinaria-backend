package com.agroveterinaria.gestion.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Lo que se cobra y se paga va hasta los 10 céntimos, igual que en la pantalla. Los costos por unidad siguen con 2 decimales. */
public final class Monto {

    private Monto() {}

    /** Se redondea una sola vez, desde el valor sin redondear: pasar antes por 2 decimales subiría 1.045 a 1.1. */
    public static BigDecimal redondear(BigDecimal valor) {
        return valor.setScale(1, RoundingMode.HALF_UP).setScale(2);
    }
}
