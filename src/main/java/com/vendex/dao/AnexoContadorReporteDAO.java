package com.vendex.dao;

import com.vendex.model.AnexoContador;

import java.time.LocalDate;

/** Datos del Excel para el contador / ATS (Ventas, Compras, Retenciones, Anulados). Solo lectura. */
public interface AnexoContadorReporteDAO {

    AnexoContador cargar(LocalDate desde, LocalDate hasta, Integer sucursalId, String filtro);
}
