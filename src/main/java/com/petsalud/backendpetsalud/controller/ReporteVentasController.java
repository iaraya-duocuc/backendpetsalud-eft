package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.service.ReporteVentasService;
import com.petsalud.backendpetsalud.service.ReporteVentasService.Reporte;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
public class ReporteVentasController {

    private final ReporteVentasService reportes;

    public ReporteVentasController(ReporteVentasService reportes) {
        this.reportes = reportes;
    }

    @GetMapping("/api/reportes/ventas")
    public Reporte consultar(@RequestParam Long sucursalId,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reportes.consultar(sucursalId, desde, hasta);
    }
}
