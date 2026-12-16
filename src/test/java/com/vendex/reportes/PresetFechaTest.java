package com.vendex.reportes;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class PresetFechaTest {

    private static final LocalDate MIERCOLES = LocalDate.of(2026, 12, 16);

    @Test
    void hoyYayer() {
        assertArrayEquals(new LocalDate[]{MIERCOLES, MIERCOLES}, PresetFecha.HOY.rango(MIERCOLES));
        LocalDate ayer = MIERCOLES.minusDays(1);
        assertArrayEquals(new LocalDate[]{ayer, ayer}, PresetFecha.AYER.rango(MIERCOLES));
    }

    @Test
    void estaSemanaEmpiezaElLunes() {
        assertArrayEquals(new LocalDate[]{
                LocalDate.of(2026, 12, 14), MIERCOLES}, PresetFecha.ESTA_SEMANA.rango(MIERCOLES));
    }

    @Test
    void esteMesYMesAnterior() {
        assertArrayEquals(new LocalDate[]{
                LocalDate.of(2026, 12, 1), MIERCOLES}, PresetFecha.ESTE_MES.rango(MIERCOLES));
        assertArrayEquals(new LocalDate[]{
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)},
                PresetFecha.MES_ANTERIOR.rango(MIERCOLES));
    }

    @Test
    void mesAnteriorCruzaDeAnio() {
        assertArrayEquals(new LocalDate[]{
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)},
                PresetFecha.MES_ANTERIOR.rango(LocalDate.of(2027, 1, 15)));
    }

    @Test
    void esteAnoEmpiezaEnEnero() {
        assertArrayEquals(new LocalDate[]{
                LocalDate.of(2026, 1, 1), MIERCOLES},
                PresetFecha.ESTE_ANO.rango(MIERCOLES));
    }
}
