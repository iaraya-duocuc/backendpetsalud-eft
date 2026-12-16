package com.petsalud.backendpetsalud.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class RecordatorioSaludProgramado {

    private final RecordatorioSaludService recordatorios;

    public RecordatorioSaludProgramado(RecordatorioSaludService recordatorios) {
        this.recordatorios = recordatorios;
    }

    @Scheduled(cron = "${petsalud.recordatorios.cron:0 0 9 * * *}", zone = "America/Santiago")
    public void generarRecordatorios() {
        recordatorios.generar(LocalDate.now(AgendaVeterinariaService.ZONA_CLINICA));
    }
}
